package dev.snowballclient.gametest;

import dev.snowballclient.client.SnowballClient;
import dev.snowballclient.client.gui.ModuleSettingsView;
import dev.snowballclient.client.hud.HudModule;
import dev.snowballclient.client.module.Module;
import dev.snowballclient.client.module.ModuleRegistry;
import dev.snowballclient.client.platform.ViewScreen;
import dev.snowballclient.client.spotify.NowPlaying;
import dev.snowballclient.client.spotify.Playback;
import dev.snowballclient.client.spotify.SpotifyCard;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.gui.screens.ChatScreen;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.List;

import static dev.snowballclient.gametest.ClientSteps.onClient;
import static org.lwjgl.glfw.GLFW.GLFW_KEY_ESCAPE;

/**
 * The Spotify card in a real game, from a fixed song (a test cannot play Spotify): playing, paused,
 * nothing playing, Spotify closed and unreadable, then with chat open, where its buttons show and a
 * click on play/pause is taken; and the Spotify settings page with its now-playing strip.
 */
public final class SnowballSpotifyGameTest implements FabricClientGameTest {
	private static final Logger LOG = LoggerFactory.getLogger("SnowballClientGameTest");

	@Override
	public void runTest(ClientGameTestContext context) {
		if (Boolean.getBoolean("snowball.scene") || ClientSteps.skipped("spotify")) {
			ClientSteps.endOnTitle(context);
			return;
		}
		List<String> problems = new ArrayList<>();
		// Other tests switch the whole Snowball HUD off and on; this one needs it on, and puts it back.
		boolean hudWasOn = onClient(context, mc -> ModuleRegistry.CLIENT_HUD.isEnabled());
		// Keystrokes shares the left edge; it is set aside while the card is photographed on its own.
		boolean keysWereOn = onClient(context, mc -> keystrokes().isEnabled());
		try (TestSingleplayerContext world = context.worldBuilder().create()) {
			context.waitTicks(40);
			world.getServer().runCommand("time set noon");
			world.getServer().runCommand("weather clear");
			onClient(context, mc -> {
				ModuleRegistry.CLIENT_HUD.enable();
				keystrokes().disable();
				// Against the left edge, as the other text pills are.
				ModuleRegistry.SPOTIFY.posX.set(0.0);
				ModuleRegistry.SPOTIFY.posY.set(0.45);
				ModuleRegistry.SPOTIFY.enable();
				return null;
			});
			// The welcome line in chat and the module toasts fade before anything is photographed.
			context.waitTicks(220);

			long now = System.currentTimeMillis();
			Playback song = new Playback("Snowfall", "Snowball Band", "Winter Sessions", "", 215_000, 61_000, true, now);
			card(context, problems, "spotify_playing", song, true, null, true);
			card(context, problems, "spotify_paused", song.paused(now), true, null, true);
			card(context, problems, "spotify_nothing_playing", Playback.NOTHING, true, null, true);
			card(context, problems, "spotify_closed", Playback.NOTHING, false, null, true);
			card(context, problems, "spotify_unreadable", Playback.NOTHING, false, "PowerShell isn't working on this PC", true);
			onClient(context, mc -> {
				ModuleRegistry.SPOTIFY.showClosed.set(false);
				return null;
			});
			card(context, problems, "spotify_closed_hidden", Playback.NOTHING, false, null, false);
			onClient(context, mc -> {
				ModuleRegistry.SPOTIFY.showClosed.set(true);
				return null;
			});

			// Chat open: the mouse is free, so the buttons show, and a click on play/pause is taken.
			NowPlaying.startFixed(song, true, null);
			context.getInput().pressKey(options -> options.keyChat);
			context.waitFor(mc -> mc.gui.screen() instanceof ChatScreen, 100);
			context.waitTicks(5);
			save(context, "spotify_chat_buttons");
			boolean taken = onClient(context, mc -> {
				int[] at = ModuleRegistry.SPOTIFY.lastBounds();
				int left = SpotifyCard.PAD + SpotifyCard.COVER + 5;
				int rowY = SpotifyCard.PAD + 1 + 20;
				return ModuleRegistry.SPOTIFY.click(at[0] + left + SpotifyCard.BUTTON + 2 + 5, at[1] + rowY + 5);
			});
			if (!taken) problems.add("A click on play/pause with chat open was not taken");
			boolean missed = onClient(context, mc -> ModuleRegistry.SPOTIFY.click(1, 1));
			if (missed) problems.add("A click away from the card was taken by it");
			context.getInput().pressKey(GLFW_KEY_ESCAPE);
			context.waitFor(mc -> mc.gui.screen() == null, 100);

			// Where the card and Keystrokes start out for a new player, both on, to see whether they meet.
			onClient(context, mc -> {
				ModuleRegistry.SPOTIFY.posX.reset();
				ModuleRegistry.SPOTIFY.posY.reset();
				keystrokes().enable();
				return null;
			});
			context.waitTicks(5);
			save(context, "spotify_default_position_with_keystrokes");
			boolean overlap = onClient(context, mc -> {
				int[] a = ModuleRegistry.SPOTIFY.lastBounds();
				int[] b = ((HudModule) keystrokes()).lastBounds();
				return a[0] < b[0] + b[2] && b[0] < a[0] + a[2] && a[1] < b[1] + b[3] && b[1] < a[1] + a[3];
			});
			LOG.info("Spotify at its default position {} Keystrokes at its default position", overlap ? "overlaps" : "is clear of");
			if (overlap) problems.add("At their default positions the Spotify card and Keystrokes overlap");
			onClient(context, mc -> {
				keystrokes().disable();
				return null;
			});

			// The Spotify settings page, with what is playing and its buttons at the top.
			onClient(context, mc -> {
				ViewScreen.show(new ModuleSettingsView(ModuleRegistry.SPOTIFY, SnowballClient.get()));
				return null;
			});
			context.waitTicks(30);
			save(context, "spotify_settings_strip");
			context.getInput().pressKey(GLFW_KEY_ESCAPE);
			context.waitTicks(10);
			onClient(context, mc -> {
				ModuleRegistry.SPOTIFY.disable();
				return null;
			});
		} finally {
			// The real reader again, and the HUD as it was, for whatever runs next.
			NowPlaying.start();
			onClient(context, mc -> {
				ModuleRegistry.CLIENT_HUD.setEnabled(hudWasOn);
				keystrokes().setEnabled(keysWereOn);
				return null;
			});
		}
		ClientSteps.endOnTitle(context);
		if (!problems.isEmpty()) throw new AssertionError("Spotify:\n  " + String.join("\n  ", problems));
	}

	private static Module keystrokes() {
		return SnowballClient.get().modules().get("keystrokes").orElseThrow();
	}

	private static void card(ClientGameTestContext context, List<String> problems, String name, Playback playback, boolean appOpen, String problem, boolean shown) {
		NowPlaying.startFixed(playback, appOpen, problem);
		context.waitTicks(5);
		save(context, name);
		int width = onClient(context, mc -> ModuleRegistry.SPOTIFY.lastBounds()[2]);
		boolean drawn = onClient(context, mc -> ModuleRegistry.SPOTIFY.localPoint(0, 0) != null);
		if (drawn != shown) problems.add(name + ": the card should " + (shown ? "show" : "hide") + " (width " + width + ")");
	}

	private static void save(ClientGameTestContext context, String name) {
		Path shot = context.takeScreenshot(name);
		String target = System.getProperty("snowball.v3screenshots", "");
		if (target.isBlank()) return;
		try {
			Path dir = Path.of(target);
			Files.createDirectories(dir);
			Path out = dir.resolve(name + ".png");
			Files.copy(shot, out, StandardCopyOption.REPLACE_EXISTING);
			LOG.info("Spotify screenshot {} -> {}", name, out);
		} catch (IOException e) {
			throw new UncheckedIOException("Could not copy the screenshot " + shot + " to " + target, e);
		}
	}
}
