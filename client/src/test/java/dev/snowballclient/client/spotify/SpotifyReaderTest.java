package dev.snowballclient.client.spotify;

import dev.snowballclient.client.module.ModuleManager;
import dev.snowballclient.client.module.misc.LyricsModule;
import dev.snowballclient.client.module.misc.SpotifyHud;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.io.PipedInputStream;
import java.io.PipedOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.AbstractExecutorService;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.BooleanSupplier;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The Spotify reader's own behaviour: one Windows watcher at a time, started again with a growing wait
 * when it stops, commands sent to it, and the states the card shows.
 */
class SpotifyReaderTest {
	/** A watcher process the test controls: what it prints, whether it runs, and what it was sent. */
	static final class FakeProcess extends Process {
		final PipedOutputStream feed = new PipedOutputStream();
		final PipedInputStream out;
		final ByteArrayOutputStream sent = new ByteArrayOutputStream();
		volatile boolean alive = true;

		FakeProcess() throws IOException {
			out = new PipedInputStream(feed, 1 << 16);
		}

		void say(String line) throws IOException {
			feed.write((line + "\n").getBytes(StandardCharsets.UTF_8));
			feed.flush();
		}

		void die() {
			alive = false;
			try {
				feed.close();
			} catch (IOException ignored) {
				// Already closed.
			}
		}

		String sent() {
			return sent.toString(StandardCharsets.US_ASCII);
		}

		@Override
		public OutputStream getOutputStream() {
			return sent;
		}

		@Override
		public InputStream getInputStream() {
			return out;
		}

		@Override
		public InputStream getErrorStream() {
			return InputStream.nullInputStream();
		}

		@Override
		public int waitFor() {
			return 0;
		}

		@Override
		public int exitValue() {
			if (alive) throw new IllegalThreadStateException();
			return 1;
		}

		/** Killed from outside: it stops, but lines it printed before may still be in the pipe. */
		@Override
		public void destroy() {
			alive = false;
		}

		@Override
		public boolean isAlive() {
			return alive;
		}
	}

	/** Runs the reader's background work at once, on the test's thread. */
	static ExecutorService direct() {
		return new AbstractExecutorService() {
			private boolean shut;

			@Override
			public void execute(Runnable command) {
				command.run();
			}

			@Override
			public void shutdown() {
				shut = true;
			}

			@Override
			public List<Runnable> shutdownNow() {
				shut = true;
				return List.of();
			}

			@Override
			public boolean isShutdown() {
				return shut;
			}

			@Override
			public boolean isTerminated() {
				return shut;
			}

			@Override
			public boolean awaitTermination(long timeout, TimeUnit unit) {
				return true;
			}
		};
	}

	private static void waitFor(BooleanSupplier condition) throws InterruptedException {
		for (int i = 0; i < 200 && !condition.getAsBoolean(); i++) Thread.sleep(10);
	}

	private final AtomicLong clock = new AtomicLong();
	private final List<FakeProcess> started = new ArrayList<>();
	private final List<List<String>> ran = new ArrayList<>();

	private NowPlaying windows() {
		return new NowPlaying(NowPlaying.Platform.WINDOWS, (command, timeout) -> {
			ran.add(command);
			return "";
		}, script -> {
			FakeProcess p = new FakeProcess();
			started.add(p);
			return p;
		}, clock::get, direct());
	}

	private long alive() {
		return started.stream().filter(FakeProcess::isAlive).count();
	}

	@Test
	void aStoppedWatcherStartsAgainAfterAGrowingWaitAndNeverTwoRun() {
		NowPlaying reader = windows();
		reader.tick(true);
		assertEquals(1, started.size());
		long[] waits = {2_000, 4_000};
		for (long wait : waits) {
			started.getLast().die();
			reader.tick(true);
			assertEquals(0, alive(), "a stopped watcher is not replaced before its wait");
			clock.addAndGet(wait - 1);
			reader.tick(true);
			assertEquals(0, alive());
			clock.addAndGet(1);
			reader.tick(true);
			assertEquals(1, alive(), "one watcher, started again after " + wait + " ms");
			for (int i = 0; i < 50; i++) reader.tick(true);
			assertEquals(1, alive());
		}
		assertEquals(3, reader.watchersStarted());
		assertEquals(NowPlaying.Status.NOT_RUNNING, reader.status(), "two quick stops are not yet a problem");

		// A third stop within seconds, without a word: PowerShell can't run here, and the player is told.
		started.getLast().die();
		reader.tick(true);
		assertEquals(NowPlaying.Status.UNAVAILABLE, reader.status());
		assertEquals(NowPlaying.POWERSHELL_PROBLEM, reader.problem());
	}

	@Test
	void aWatcherThatSpeaksWorksAndClearsTheProblem() throws Exception {
		NowPlaying reader = windows();
		for (int i = 0; i < 3; i++) {
			reader.tick(true);
			started.getLast().die();
			reader.tick(true);
			clock.addAndGet(NowPlaying.BACKOFF_MAX_MS);
		}
		assertEquals(NowPlaying.Status.UNAVAILABLE, reader.status());
		reader.tick(true);
		FakeProcess working = started.getLast();
		working.say("S:1\t215000\t61000\tSong\tArtist\tAlbum");
		waitFor(() -> reader.status() == NowPlaying.Status.PLAYING);
		assertEquals(NowPlaying.Status.PLAYING, reader.status());
		assertNull(reader.problem());
		assertEquals("Album", reader.playback().album());

		// It has spoken, so when it stops it is started again after the shortest wait.
		reader.tick(true);
		working.die();
		reader.tick(true);
		clock.addAndGet(NowPlaying.BACKOFF_MIN_MS);
		reader.tick(true);
		assertEquals(1, alive());
	}

	@Test
	void theWatcherEndsWhenNothingWantsTheSongAndWhenTheGameStops() {
		NowPlaying reader = windows();
		reader.tick(true);
		clock.addAndGet(15_001);
		reader.tick(false);
		assertEquals(0, alive(), "idle for 15 s");
		reader.tick(true);
		assertEquals(1, alive(), "wanted again: started at once, no wait");
		reader.stop();
		assertEquals(0, alive(), "the game stopping ends it");
		assertEquals(2, started.size());
	}

	@Test
	void controlsGoToTheWatcherAndOnlyFallBackToMediaKeysWithoutOne() {
		NowPlaying reader = windows();
		reader.control(NowPlaying.Action.PLAY_PAUSE);
		assertEquals(1, ran.size(), "no watcher yet: the media key");
		assertTrue(String.join(" ", ran.getFirst()).contains("[char]179"));

		reader.tick(true);
		reader.control(NowPlaying.Action.NEXT);
		reader.control(NowPlaying.Action.PREVIOUS);
		reader.control(NowPlaying.Action.PLAY_PAUSE);
		assertEquals("N\nB\nP\n", started.getLast().sent());
		assertEquals(1, ran.size(), "no new process for a press while the watcher runs");
	}

	@Test
	void linesFromAStoppedWatcherAreOldNews() throws Exception {
		NowPlaying reader = windows();
		reader.tick(true);
		FakeProcess first = started.getFirst();
		first.say("N:");
		waitFor(reader::answered);
		clock.addAndGet(15_001);
		reader.tick(false);
		first.say("S:1\t215000\t61000\tLate\tArtist\tAlbum");
		Thread.sleep(150);
		assertFalse(reader.playback().hasTrack());
	}

	@Test
	void theStatusSaysClosedQuietPlayingPausedOrWhy() {
		Playback playing = new Playback("Song", "Artist", "Album", "", 1000, 0, true, 0);
		assertEquals(NowPlaying.Status.NOT_RUNNING, NowPlaying.status(null, false, Playback.NOTHING));
		assertEquals(NowPlaying.Status.IDLE, NowPlaying.status(null, true, Playback.NOTHING));
		assertEquals(NowPlaying.Status.PLAYING, NowPlaying.status(null, true, playing));
		assertEquals(NowPlaying.Status.PAUSED, NowPlaying.status(null, true, playing.paused(5)));
		assertEquals(NowPlaying.Status.UNAVAILABLE, NowPlaying.status("why", true, playing));
	}

	@Test
	void macOsRefusingPermissionIsAProblemNotAClosedSpotify() {
		Exception[] answer = {new NowPlaying.NotAllowed()};
		NowPlaying reader = new NowPlaying(NowPlaying.Platform.MAC, (command, timeout) -> {
			if (answer[0] != null) throw answer[0];
			return "playing\nSong\nArtist\nAlbum\n215000\n61";
		}, script -> {
			throw new IOException("no watcher on macOS");
		}, clock::get, direct());
		reader.tick(true);
		assertEquals(NowPlaying.Status.UNAVAILABLE, reader.status());
		assertEquals(NowPlaying.MAC_PERMISSION_PROBLEM, reader.problem());

		answer[0] = new IOException("Cannot run program \"osascript\"");
		clock.addAndGet(2_000);
		reader.tick(true);
		assertEquals(NowPlaying.MAC_MISSING_PROBLEM, reader.problem());

		answer[0] = new IllegalStateException("Spotify closed");
		clock.addAndGet(2_000);
		reader.tick(true);
		assertEquals(NowPlaying.Status.NOT_RUNNING, reader.status());

		answer[0] = null;
		clock.addAndGet(2_000);
		reader.tick(true);
		assertEquals(NowPlaying.Status.PLAYING, reader.status());
		assertNull(reader.problem());

		assertTrue(NowPlaying.refusedAutomation("execution error: Not authorized to send Apple events to Spotify. (-1743)"));
		assertFalse(NowPlaying.refusedAutomation("execution error: Spotify got an error (-600)"));
	}

	@Test
	void theWatcherScriptReadsCommandsAndSendsThemToSpotify() {
		String script = NowPlaying.WATCHER;
		assertTrue(script.contains("OpenStandardInput()"));
		assertTrue(script.contains("ReadLineAsync()"));
		assertTrue(script.contains("if($c -eq $null){exit}"), "the game closing the watcher's input ends it");
		assertTrue(script.contains("TryTogglePlayPauseAsync()") && script.contains("TrySkipNextAsync()") && script.contains("TrySkipPreviousAsync()"));
		assertEquals('P', NowPlaying.commandLetter(NowPlaying.Action.PLAY_PAUSE));
		assertEquals('N', NowPlaying.commandLetter(NowPlaying.Action.NEXT));
		assertEquals('B', NowPlaying.commandLetter(NowPlaying.Action.PREVIOUS));
	}

	@Test
	void lyricsAskForTheSongWithTheSpotifyHudOff() {
		NowPlaying fixed = NowPlaying.startFixed(Playback.NOTHING, true, null);
		ModuleManager modules = new ModuleManager();
		SpotifyHud hud = modules.register(new SpotifyHud());
		LyricsModule lyrics = modules.register(new LyricsModule());
		hud.setEnabled(false);
		lyrics.setEnabled(true);
		assertFalse(fixed.wanted());
		modules.tick();
		assertTrue(fixed.wanted(), "Lyrics keep the reader going on their own");
		fixed.stop();
	}
}
