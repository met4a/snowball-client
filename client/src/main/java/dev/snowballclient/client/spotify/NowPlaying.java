package dev.snowballclient.client.spotify;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.function.LongSupplier;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Reads the song the Spotify app on this computer is playing. There is nothing to sign in to: the
 * game asks the system the way any music widget does.
 *
 * <ul>
 *   <li><b>Windows</b>: the system's media session, which Spotify fills in with the song, artist,
 *       album, cover and time (what the volume flyout shows). Where that is missing, the Spotify
 *       window's title, which is "Artist - Song" while it plays. One small PowerShell loop watches
 *       both (it ends with the game), so nothing new starts every few seconds.</li>
 *   <li><b>macOS</b>: Spotify's AppleScript, which also gives the album, the cover and the time.
 *       macOS asks once whether Minecraft may talk to Spotify.</li>
 *   <li><b>Linux</b>: MPRIS over D-Bus, the standard every Linux music player speaks.</li>
 * </ul>
 *
 * Play/pause and skip go to Spotify itself: on Windows through the watcher, to Spotify's own media
 * session (the keyboard's media keys only when there is no watcher or no session). Everything runs on
 * a background thread. {@link #status()} says whether Spotify is closed, quiet, playing or paused, or
 * why it can't be read.
 */
public final class NowPlaying {
	private static final Logger LOGGER = LogManager.getLogger("SnowballClient/Spotify");
	private static final long POLL_MS = 2_000;
	/** How long nobody needs the song before the watcher stops. */
	private static final long IDLE_STOP_MS = 15_000;
	/** Covers Windows hands over directly are keyed by this, then the song; addresses are fetched. */
	static final String SESSION_COVER = "session:";
	/** A new reading this close to where the song was expected to be is jitter, not a seek. */
	private static final long DRIFT_MS = 1_500;
	/** A watcher that stops is started again after this, doubling each time up to {@link #BACKOFF_MAX_MS}. */
	static final long BACKOFF_MIN_MS = 2_000;
	static final long BACKOFF_MAX_MS = 60_000;
	/** A watcher that stops this soon without saying anything counts as one that cannot run. */
	static final long QUICK_DEATH_MS = 10_000;
	/** After this many such stops in a row, the reader says Spotify can't be read (and keeps trying). */
	static final int QUICK_DEATHS_TO_GIVE_UP = 3;
	static final String POWERSHELL_PROBLEM = "PowerShell isn't working on this PC";
	static final String MAC_PERMISSION_PROBLEM = "Allow Minecraft to control Spotify: System Settings, Privacy & Security, Automation";
	static final String MAC_MISSING_PROBLEM = "osascript is missing";
	static final String LINUX_MISSING_PROBLEM = "dbus-send isn't installed";

	public enum Platform { WINDOWS, MAC, LINUX, OTHER }

	public enum Action { PLAY_PAUSE, NEXT, PREVIOUS }

	/** What the reader knows: Spotify closed, open with nothing playing, playing, paused, or unreadable. */
	public enum Status { NOT_RUNNING, IDLE, PLAYING, PAUSED, UNAVAILABLE }

	/** Runs a short command and returns what it printed; replaced in tests. */
	interface Runner {
		String run(List<String> command, long timeoutMs) throws Exception;
	}

	/** Starts the Windows watcher from its script; replaced in tests. */
	interface Spawner {
		Process start(String script) throws IOException;
	}

	/** macOS said this game may not control Spotify (AppleScript error -1743). */
	static final class NotAllowed extends Exception {
		NotAllowed() {
			super("not allowed to control Spotify");
		}
	}

	private static volatile NowPlaying instance;

	private final Platform platform;
	private final Runner runner;
	private final Spawner spawner;
	private final LongSupplier clock;
	private final ExecutorService worker;
	private final AlbumArt art = new AlbumArt();
	private volatile Playback playback = Playback.NOTHING;
	private volatile boolean appOpen;
	private volatile boolean answered;
	/** Why Spotify can't be read, in words for the player; null while it can. */
	private volatile String problem;
	private volatile long wantedUntil;
	private volatile long nextPoll;
	private volatile boolean busy;
	private volatile Process watcher;
	/** The last watcher a line came from: one that has spoken is working. */
	private volatile Process heardFrom;
	private long watcherStarted;
	private long restartAt;
	private long backoffMs = BACKOFF_MIN_MS;
	private int quickDeaths;
	private int watchersStarted;

	NowPlaying(Platform platform, Runner runner, LongSupplier clock, ExecutorService worker) {
		this(platform, runner, NowPlaying::spawnWatcher, clock, worker);
	}

	NowPlaying(Platform platform, Runner runner, Spawner spawner, LongSupplier clock, ExecutorService worker) {
		this.platform = platform;
		this.runner = runner;
		this.spawner = spawner;
		this.clock = clock;
		this.worker = worker;
	}

	public static NowPlaying start() {
		ExecutorService worker = Executors.newSingleThreadExecutor(r -> {
			Thread t = new Thread(r, "snowball-spotify");
			t.setDaemon(true);
			t.setPriority(Thread.MIN_PRIORITY);
			return t;
		});
		instance = new NowPlaying(detect(), NowPlaying::runProcess, System::currentTimeMillis, worker);
		return instance;
	}

	/**
	 * A reader that always says the same thing, for the game tests and the benchmark: it starts no
	 * process and asks no system. Never used in a normal game.
	 */
	public static NowPlaying startFixed(Playback playback, boolean appOpen, String problem) {
		NowPlaying fixed = new NowPlaying(Platform.OTHER, (command, timeout) -> null, script -> {
			throw new IOException("fixed reader");
		}, System::currentTimeMillis, Executors.newSingleThreadExecutor());
		fixed.playback = playback;
		fixed.appOpen = appOpen;
		fixed.problem = problem;
		fixed.answered = true;
		NowPlaying old = instance;
		instance = fixed;
		if (old != null) old.stop();
		return fixed;
	}

	/** The running reader, or null before the client started it. */
	public static NowPlaying get() {
		return instance;
	}

	static Platform detect() {
		String os = System.getProperty("os.name", "").toLowerCase(Locale.ROOT);
		if (os.contains("win")) return Platform.WINDOWS;
		if (os.contains("mac")) return Platform.MAC;
		if (os.contains("linux") || os.contains("bsd")) return Platform.LINUX;
		return Platform.OTHER;
	}

	public Platform platform() {
		return platform;
	}

	public Playback playback() {
		return playback;
	}

	/** Whether the Spotify app is open at all. */
	public boolean appOpen() {
		return appOpen;
	}

	public AlbumArt art() {
		return art;
	}

	/** Whether the reader has had any answer yet; until then nothing is known, not even that Spotify is closed. */
	public boolean answered() {
		return answered || problem != null;
	}

	/** Why Spotify can't be read, in words for the player, or null while it can. */
	public String problem() {
		return problem;
	}

	public Status status() {
		return status(problem, appOpen, playback);
	}

	static Status status(String problem, boolean appOpen, Playback playback) {
		if (problem != null) return Status.UNAVAILABLE;
		if (!appOpen) return Status.NOT_RUNNING;
		if (!playback.hasTrack()) return Status.IDLE;
		return playback.playing() ? Status.PLAYING : Status.PAUSED;
	}

	/** How many Windows watchers this reader has started, for tests. */
	int watchersStarted() {
		return watchersStarted;
	}

	/** Whether something has asked for the song recently enough to keep the reader going, for tests. */
	boolean wanted() {
		return clock.getAsLong() <= wantedUntil;
	}

	/** Call every client tick; {@code wanted} while something shows the song. */
	public void tick(boolean wanted) {
		long now = clock.getAsLong();
		if (wanted) wantedUntil = now + IDLE_STOP_MS;
		if (now > wantedUntil) {
			if (watcher != null) stopWatcher();
			return;
		}
		if (platform == Platform.WINDOWS) {
			Process running = watcher;
			if (running != null && !running.isAlive()) watcherStopped(running, now);
			else if (running != null && heardFrom == running && (quickDeaths > 0 || backoffMs != BACKOFF_MIN_MS)) {
				// It speaks, so it works: the next stop starts again from a short wait.
				quickDeaths = 0;
				backoffMs = BACKOFF_MIN_MS;
			}
			if (watcher == null && now >= restartAt) startWatcher(now);
			return;
		}
		if (platform == Platform.OTHER || busy || now < nextPoll) return;
		busy = true;
		nextPoll = now + POLL_MS;
		worker.execute(() -> {
			try {
				poll();
			} finally {
				busy = false;
			}
		});
	}

	public void control(Action action) {
		// On Windows the running watcher hands the command to Spotify's own session.
		if (platform == Platform.WINDOWS && sendToWatcher(action)) return;
		List<String> command = controlCommand(platform, action);
		if (command.isEmpty()) return;
		worker.execute(() -> {
			try {
				runner.run(command, 5_000);
				nextPoll = 0;
			} catch (Exception e) {
				LOGGER.debug("Spotify {} failed: {}", action, e.toString());
			}
		});
	}

	/** The letter the watcher reads for each action. */
	static char commandLetter(Action action) {
		return switch (action) {
			case PLAY_PAUSE -> 'P';
			case NEXT -> 'N';
			case PREVIOUS -> 'B';
		};
	}

	private boolean sendToWatcher(Action action) {
		Process running = watcher;
		if (running == null || !running.isAlive()) return false;
		try {
			OutputStream in = running.getOutputStream();
			in.write(new byte[]{(byte) commandLetter(action), '\n'});
			in.flush();
			return true;
		} catch (IOException e) {
			LOGGER.debug("Could not send {} to the Spotify watcher: {}", action, e.toString());
			return false;
		}
	}

	public void stop() {
		stopWatcher();
		worker.shutdownNow();
	}

	// ---- macOS and Linux: asked every couple of seconds ----

	private void poll() {
		long now = clock.getAsLong();
		try {
			Playback next;
			if (platform == Platform.MAC) {
				next = parseAppleScript(runner.run(List.of("osascript", "-e", APPLESCRIPT), 4_000), now);
			} else {
				String status = runner.run(mpris("PlaybackStatus"), 3_000);
				next = status == null || status.isBlank() ? null : parseMpris(runner.run(mpris("Metadata"), 3_000), status, runner.run(mpris("Position"), 3_000), now);
			}
			problem = null;
			accept(next, now);
		} catch (NotAllowed e) {
			problem = MAC_PERMISSION_PROBLEM;
			accept(null, now);
		} catch (IOException e) {
			// The program itself could not be started: it is missing, not Spotify.
			problem = platform == Platform.MAC ? MAC_MISSING_PROBLEM : LINUX_MISSING_PROBLEM;
			accept(null, now);
		} catch (Exception e) {
			// No Spotify or no D-Bus session: there is simply nothing to show.
			problem = null;
			accept(null, now);
		}
	}

	private void accept(Playback next, long now) {
		answered = true;
		appOpen = next != null;
		if (next == null) {
			playback = Playback.NOTHING;
			return;
		}
		playback = next;
		if (next.artUrl().startsWith(SESSION_COVER)) art.expect(next.artUrl());
		else if (!next.artUrl().isEmpty()) art.load(next.artUrl());
	}

	// ---- Windows: one watcher reads the media session and the window title ----

	private static Process spawnWatcher(String script) throws IOException {
		// Encoded, so the script's quotes reach PowerShell untouched by Windows' argument parsing.
		String encoded = Base64.getEncoder().encodeToString(script.getBytes(StandardCharsets.UTF_16LE));
		return new ProcessBuilder("powershell.exe", "-NoProfile", "-NonInteractive", "-ExecutionPolicy", "Bypass", "-EncodedCommand", encoded)
				.redirectErrorStream(true)
				.start();
	}

	private void startWatcher(long now) {
		String script = WATCHER.replace("GAME_PID", Long.toString(ProcessHandle.current().pid()));
		watcherStarted = now;
		watchersStarted++;
		try {
			Process process = spawner.start(script);
			watcher = process;
			Thread reader = new Thread(() -> readWatcher(process), "snowball-spotify-watch");
			reader.setDaemon(true);
			reader.start();
		} catch (IOException e) {
			LOGGER.debug("Could not watch Spotify: {}", e.toString());
			problem = POWERSHELL_PROBLEM;
			waitBeforeRestart(now);
		}
	}

	/**
	 * The watcher ended without being asked to. It is started again after a wait that doubles each
	 * time; one that keeps ending at once without a word means PowerShell can't run here, which the
	 * player is told (the reader still tries now and then, in case that changes).
	 */
	private void watcherStopped(Process dead, long now) {
		watcher = null;
		boolean quick = heardFrom != dead && now - watcherStarted < QUICK_DEATH_MS;
		quickDeaths = quick ? quickDeaths + 1 : 0;
		if (quickDeaths >= QUICK_DEATHS_TO_GIVE_UP) problem = POWERSHELL_PROBLEM;
		LOGGER.debug("The Spotify watcher stopped (exit {}); trying again in {} ms", dead.exitValue(), backoffMs);
		waitBeforeRestart(now);
	}

	private void waitBeforeRestart(long now) {
		restartAt = now + backoffMs;
		backoffMs = Math.min(BACKOFF_MAX_MS, backoffMs * 2);
	}

	/**
	 * Prints what Spotify is playing every second, in UTF-8 so every song name survives, and ends by
	 * itself when the game is gone (its process ends, or it closes the watcher's input). From the
	 * media session: "S:" playing, length, position, song, artist, album (tab-separated), then "C:"
	 * song, artist, album and the cover in base64 once per song (empty when it has none). Without a
	 * session: "T:" and the window title, or "N:".
	 * It reads commands on its input without waiting for them (P play/pause, N next, B previous) and
	 * hands them to Spotify's own session, so another app playing music is never paused instead; the
	 * keyboard's media keys are the fallback. It looks for a command every 100 ms.
	 * PowerShell names ignore case, so the WinRT types are $TM, $TP... and never clash with $p, $r...
	 * Windows PowerShell cannot see the cover stream's own methods; reflection reaches them.
	 */
	static final String WATCHER = String.join("\n",
			"[Console]::OutputEncoding=[Text.Encoding]::UTF8",
			"$in=New-Object IO.StreamReader([Console]::OpenStandardInput())",
			"$cmd=$in.ReadLineAsync()",
			"$sh=$null",
			"$g=$null",
			"try{Add-Type -AssemblyName System.Runtime.WindowsRuntime",
			"$m=[System.WindowsRuntimeSystemExtensions].GetMethods()|?{$_.Name -eq 'AsTask' -and $_.GetParameters().Count -eq 1 -and $_.GetParameters()[0].ParameterType.Name -eq 'IAsyncOperation`1'}|select -First 1",
			"function W($o,$t){$k=$m.MakeGenericMethod($t).Invoke($null,@($o));if($k.Wait(3000)){$k.Result}}",
			"$TM=[Windows.Media.Control.GlobalSystemMediaTransportControlsSessionManager,Windows.Media.Control,ContentType=WindowsRuntime]",
			"$TP=[Windows.Media.Control.GlobalSystemMediaTransportControlsSessionMediaProperties,Windows.Media.Control,ContentType=WindowsRuntime]",
			"$TR=[Windows.Storage.Streams.IRandomAccessStreamWithContentType,Windows.Storage.Streams,ContentType=WindowsRuntime]",
			"$TI=[Windows.Storage.Streams.IInputStream,Windows.Storage.Streams,ContentType=WindowsRuntime]",
			"$TA=[System.IO.WindowsRuntimeStreamExtensions].GetMethod('AsStreamForRead',[type[]]@($TI))",
			"$g=W ($TM::RequestAsync()) $TM}catch{$g=$null}",
			"function C($v){([string]$v) -replace \"[`t`r`n]\",' '}",
			"function K($c){$ok=$false",
			"if($g){try{$q=$g.GetSessions()|?{$_.SourceAppUserModelId -like '*Spotify*'}|select -First 1",
			"if($q){$o=switch($c){'P'{$q.TryTogglePlayPauseAsync()}'N'{$q.TrySkipNextAsync()}'B'{$q.TrySkipPreviousAsync()}};if($o){[void](W $o ([bool]));$ok=$true}}}catch{$ok=$false}}",
			"if(-not $ok){$v=switch($c){'P'{179}'N'{176}'B'{177}};if($v){if(-not $sh){$sh=New-Object -ComObject WScript.Shell};$sh.SendKeys([string][char]$v)}}}",
			"$last=$null",
			"while($true){",
			"if(-not (Get-Process -Id GAME_PID -ErrorAction SilentlyContinue)){exit}",
			"$s=$null;$p=$null",
			"if($g){try{$s=$g.GetSessions()|?{$_.SourceAppUserModelId -like '*Spotify*'}|select -First 1;if($s){$p=W ($s.TryGetMediaPropertiesAsync()) $TP}}catch{$p=$null}}",
			"if($p -and $p.Title){",
			"$t=$s.GetTimelineProperties();$on=[int]($s.GetPlaybackInfo().PlaybackStatus -eq 'Playing')",
			"$end=[long]$t.EndTime.TotalMilliseconds;$pos=$t.Position.TotalMilliseconds",
			"if($on -and $end -gt 0){$pos+=([DateTimeOffset]::Now-$t.LastUpdatedTime).TotalMilliseconds}",
			"$pos=[long][Math]::Max(0,[Math]::Min($pos,[Math]::Max($end,0)))",
			"$f=(C $p.Title)+\"`t\"+(C $p.Artist)+\"`t\"+(C $p.AlbumTitle)",
			"[Console]::Out.WriteLine('S:'+$on+\"`t\"+$end+\"`t\"+$pos+\"`t\"+$f)",
			"if($f -ne $last){$last=$f;$d=''",
			"try{if($p.Thumbnail){$r=W ($p.Thumbnail.OpenReadAsync()) $TR;$n=$TA.Invoke($null,@($r));$b=New-Object IO.MemoryStream;$n.CopyTo($b);$n.Dispose();$d=[Convert]::ToBase64String($b.ToArray())}}catch{$d=''}",
			"[Console]::Out.WriteLine('C:'+$f+\"`t\"+$d)}",
			"}else{$last=$null",
			"$w=(Get-Process Spotify -ErrorAction SilentlyContinue|?{$_.MainWindowTitle}|select -First 1).MainWindowTitle",
			"if($w){[Console]::Out.WriteLine('T:'+$w)}else{[Console]::Out.WriteLine('N:')}}",
			"[Console]::Out.Flush()",
			"for($i=0;$i -lt 10 -and -not $cmd.IsCompleted;$i++){Start-Sleep -Milliseconds 100}",
			"if($cmd.IsCompleted){$c=$cmd.Result;if($c -eq $null){exit};K $c.Trim();$cmd=$in.ReadLineAsync()}}");

	private void readWatcher(Process process) {
		try (BufferedReader in = new BufferedReader(new InputStreamReader(process.getInputStream(), StandardCharsets.UTF_8))) {
			String line;
			while ((line = in.readLine()) != null) {
				// A watcher that was stopped (or replaced) may still have lines buffered; they are old news.
				if (process != watcher) break;
				if (heardFrom != process) {
					heardFrom = process;
					problem = null;
				}
				long now = clock.getAsLong();
				if (line.startsWith("N:")) accept(null, now);
				else if (line.startsWith("T:")) accept(fromWindowTitle(line.substring(2).trim(), playback, now), now);
				else if (line.startsWith("S:")) {
					Playback next = fromSession(line.substring(2), playback, now);
					if (next != null) accept(next, now);
				} else if (line.startsWith("C:")) cover(line.substring(2));
			}
		} catch (IOException ignored) {
			// The watcher was stopped.
		}
	}

	/** A "C:" line: the cover Windows holds for a song, or nothing when it has none. */
	private void cover(String line) {
		String[] f = line.split("\t", -1);
		if (f.length < 4) return;
		byte[] bytes;
		try {
			bytes = f[3].isBlank() ? null : Base64.getDecoder().decode(f[3].trim());
		} catch (IllegalArgumentException e) {
			bytes = null;
		}
		art.accept(sessionKey(f[0], f[1], f[2]), bytes);
	}

	private void stopWatcher() {
		Process held = watcher;
		watcher = null;
		if (held == null) return;
		try {
			// Closing its input ends the script by itself; destroy makes sure.
			held.getOutputStream().close();
		} catch (IOException ignored) {
			// It is ending anyway.
		}
		held.destroy();
	}

	// ---- reading the answers (static, so they can be tested) ----

	/**
	 * Spotify for Windows titles its window "Artist - Song" while a song plays, and "Spotify",
	 * "Spotify Free" or "Spotify Premium" while paused; then the last song is kept, marked paused.
	 */
	static Playback fromWindowTitle(String title, Playback previous, long now) {
		if (title == null || title.isEmpty()) return null;
		String lower = title.toLowerCase(Locale.ROOT);
		if (lower.equals("spotify") || lower.startsWith("spotify ")) {
			return previous != null && previous.hasTrack() ? previous.paused(now) : Playback.NOTHING;
		}
		int dash = title.indexOf(" - ");
		if (dash <= 0) return new Playback(title, "", "", "", 0, 0, true, now);
		return new Playback(title.substring(dash + 3).trim(), title.substring(0, dash).trim(), "", "", 0, 0, true, now);
	}

	static String sessionKey(String track, String artist, String album) {
		return SESSION_COVER + track.trim() + "\n" + artist.trim() + "\n" + album.trim();
	}

	/**
	 * An "S:" line from the Windows media session: playing (1/0), length and position in ms, song,
	 * artist, album. A position within a second or so of where the last reading said the song would
	 * be keeps the old timing, so the progress bar and lyrics do not twitch at every reading.
	 */
	static Playback fromSession(String line, Playback previous, long now) {
		String[] f = line.split("\t", -1);
		if (f.length < 6 || f[3].isBlank()) return null;
		boolean playing = f[0].trim().equals("1");
		long duration = Math.max(0, (long) number(f[1]));
		long position = Math.max(0, (long) number(f[2]));
		String track = f[3].trim();
		String artist = f[4].trim();
		String album = f[5].trim();
		String cover = sessionKey(track, artist, album);
		if (previous != null && previous.sameSong(new Playback(track, artist, album, cover, 0, 0, playing, now)) && previous.playing() && playing
				&& previous.durationMs() == duration && Math.abs(previous.progressAt(now) - position) < DRIFT_MS) {
			return new Playback(track, artist, album, cover, duration, previous.progressMs(), true, previous.readAt());
		}
		return new Playback(track, artist, album, cover, duration, position, playing, now);
	}

	static final String APPLESCRIPT = String.join("\n",
			"if application \"Spotify\" is running then",
			"tell application \"Spotify\"",
			"set s to player state as string",
			"if s is \"stopped\" then return \"stopped\"",
			"set t to current track",
			"return s & linefeed & (name of t) & linefeed & (artist of t) & linefeed & (album of t) & linefeed & (duration of t) & linefeed & (player position) & linefeed & (artwork url of t)",
			"end tell",
			"else",
			"return \"closed\"",
			"end if");

	/** Lines: state, song, artist, album, length in ms, position in seconds, cover. */
	static Playback parseAppleScript(String out, long now) {
		if (out == null) return null;
		String[] lines = out.strip().split("\\R", -1);
		if (lines.length == 0 || lines[0].equals("closed")) return null;
		if (lines[0].equals("stopped") || lines.length < 4) return Playback.NOTHING;
		boolean playing = lines[0].equals("playing");
		long duration = lines.length > 4 ? (long) number(lines[4]) : 0;
		long position = lines.length > 5 ? Math.round(number(lines[5]) * 1000) : 0;
		String art = lines.length > 6 ? lines[6].trim() : "";
		return new Playback(lines[1].trim(), lines[2].trim(), lines[3].trim(), art, duration, position, playing, now);
	}

	private static List<String> mpris(String property) {
		List<String> command = new ArrayList<>(List.of("dbus-send", "--print-reply", "--session", "--dest=org.mpris.MediaPlayer2.spotify",
				"/org/mpris/MediaPlayer2", "org.freedesktop.DBus.Properties.Get", "string:org.mpris.MediaPlayer2.Player"));
		command.add("string:" + property);
		return command;
	}

	private static final Pattern ENTRY = Pattern.compile("string \"(xesam:title|xesam:album|xesam:artist|mpris:length|mpris:artUrl)\"\\s*variant\\s*(.*?)(?=dict entry\\(|\\z)", Pattern.DOTALL);
	private static final Pattern STRING = Pattern.compile("string \"((?:[^\"\\\\]|\\\\.)*)\"");
	private static final Pattern NUMBER = Pattern.compile("(?:int64|uint64|int32|double)\\s+(-?[0-9.]+)");

	/** dbus-send's printout of the Metadata, PlaybackStatus and Position properties. */
	static Playback parseMpris(String metadata, String status, String position, long now) {
		if (metadata == null || status == null) return null;
		String title = "";
		String album = "";
		String art = "";
		long lengthUs = 0;
		List<String> artists = new ArrayList<>();
		Matcher m = ENTRY.matcher(metadata);
		while (m.find()) {
			String key = m.group(1);
			String value = m.group(2);
			switch (key) {
				case "mpris:length" -> {
					Matcher n = NUMBER.matcher(value);
					if (n.find()) lengthUs = (long) number(n.group(1));
				}
				case "xesam:artist" -> {
					Matcher s = STRING.matcher(value);
					while (s.find()) artists.add(unescape(s.group(1)));
				}
				default -> {
					Matcher s = STRING.matcher(value);
					String text = s.find() ? unescape(s.group(1)) : "";
					if (key.equals("xesam:title")) title = text;
					else if (key.equals("xesam:album")) album = text;
					else art = text;
				}
			}
		}
		Matcher st = STRING.matcher(status);
		String state = st.find() ? st.group(1) : "";
		if (title.isEmpty() || state.equals("Stopped")) return Playback.NOTHING;
		long positionUs = 0;
		if (position != null) {
			Matcher n = NUMBER.matcher(position);
			if (n.find()) positionUs = (long) number(n.group(1));
		}
		// Spotify on Linux has long reported art on open.spotify.com; its images live on i.scdn.co.
		if (art.startsWith("https://open.spotify.com/image/")) art = "https://i.scdn.co/image/" + art.substring("https://open.spotify.com/image/".length());
		return new Playback(title, String.join(", ", artists), album, art, lengthUs / 1000, positionUs / 1000, state.equals("Playing"), now);
	}

	static List<String> controlCommand(Platform platform, Action action) {
		return switch (platform) {
			case MAC -> List.of("osascript", "-e", "if application \"Spotify\" is running then tell application \"Spotify\" to "
					+ switch (action) {
				case PLAY_PAUSE -> "playpause";
				case NEXT -> "next track";
				case PREVIOUS -> "previous track";
			});
			case LINUX -> List.of("dbus-send", "--print-reply", "--session", "--dest=org.mpris.MediaPlayer2.spotify", "/org/mpris/MediaPlayer2",
					"org.mpris.MediaPlayer2.Player." + switch (action) {
						case PLAY_PAUSE -> "PlayPause";
						case NEXT -> "Next";
						case PREVIOUS -> "Previous";
					});
			// Windows: the keyboard's own media keys, which Spotify answers to.
			case WINDOWS -> List.of("powershell.exe", "-NoProfile", "-NonInteractive", "-Command",
					"(New-Object -ComObject WScript.Shell).SendKeys([char]" + switch (action) {
						case PLAY_PAUSE -> 179;
						case NEXT -> 176;
						case PREVIOUS -> 177;
					} + ")");
			case OTHER -> List.of();
		};
	}

	private static double number(String text) {
		try {
			// Some languages write AppleScript decimals with a comma.
			return Double.parseDouble(text.trim().replace(',', '.'));
		} catch (NumberFormatException e) {
			return 0;
		}
	}

	private static String unescape(String text) {
		return text.replace("\\\"", "\"").replace("\\\\", "\\");
	}

	private static String runProcess(List<String> command, long timeoutMs) throws Exception {
		Process process = new ProcessBuilder(command).start();
		try (InputStream out = process.getInputStream(); InputStream err = process.getErrorStream()) {
			process.getOutputStream().close();
			// The answers (and errors) are a few lines long, well inside what the pipes hold while we wait.
			if (!process.waitFor(timeoutMs, TimeUnit.MILLISECONDS)) {
				process.destroyForcibly();
				return null;
			}
			if (process.exitValue() != 0) {
				if (refusedAutomation(new String(err.readAllBytes(), StandardCharsets.UTF_8))) throw new NotAllowed();
				return null;
			}
			return new String(out.readAllBytes(), StandardCharsets.UTF_8);
		}
	}

	/** osascript's error when macOS has not let this program control Spotify: "Not authorized to send Apple events" (-1743). */
	static boolean refusedAutomation(String stderr) {
		return stderr != null && (stderr.contains("-1743") || stderr.contains("Not authorized to send Apple events"));
	}
}
