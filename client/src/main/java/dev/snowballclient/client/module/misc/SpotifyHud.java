package dev.snowballclient.client.module.misc;

import dev.snowballclient.client.gui.theme.Theme;
import dev.snowballclient.client.hud.HudModule;
import dev.snowballclient.client.hud.NotificationCenter;
import dev.snowballclient.client.module.ModuleCategory;
import dev.snowballclient.client.module.setting.BooleanSetting;
import dev.snowballclient.client.module.setting.NumberSetting;
import dev.snowballclient.client.platform.GuiCanvas;
import dev.snowballclient.client.platform.MinecraftTextures;
import dev.snowballclient.client.spotify.NowPlaying;
import dev.snowballclient.client.spotify.Playback;
import dev.snowballclient.client.spotify.SpotifyCard;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.ChatScreen;

/**
 * Shows the song the Spotify app on this computer is playing. Nothing to sign in to: the song is
 * read from Spotify itself (see {@link NowPlaying}). While chat is open the mouse is free, so the card
 * shows previous, play/pause and next to click; the Spotify keys under Controls work any time.
 */
public final class SpotifyHud extends HudModule {
	public final BooleanSetting cover = setting(new BooleanSetting("cover", "Album cover", "Show the album cover of the song playing", true));
	public final BooleanSetting progress = setting(new BooleanSetting("progress", "Progress bar", "How far through the song, where the system says", true));
	public final BooleanSetting announce = setting(new BooleanSetting("announce", "Announce new songs", "A notification when the song changes", false));
	public final BooleanSetting showClosed = setting(new BooleanSetting("show_closed", "When Spotify is closed", "Say so in one line instead of hiding the card", true));
	public final NumberSetting maxWidth = setting(new NumberSetting("max_width", "Width", "Widest the card gets before names are shortened", 170, 100, 300, 10));

	private final GuiCanvas canvas = new GuiCanvas();
	private Playback shown = Playback.NOTHING;
	/** Where the mouse was over the chat screen last frame, in GUI units. */
	private double mouseX = -1;
	private double mouseY = -1;
	private int cardWidth;
	private int cardHeight;

	public SpotifyHud() {
		// Below Keystrokes (left, middle) and above the Toggle Sprint label (left, bottom). At 0.62 the
		// card sat under the CPS tiles.
		super("spotify", "Spotify", "The song Spotify is playing", ModuleCategory.MISC, 0.0, 0.83);
	}

	/** Follows the mouse over the chat screen, for the buttons' hover. Called once at start-up. */
	public void install() {
		ScreenEvents.AFTER_INIT.register((client, screen, w, h) -> {
			if (!(screen instanceof ChatScreen)) return;
			ScreenEvents.afterExtract(screen).register((s, graphics, x, y, tick) -> {
				mouseX = x;
				mouseY = y;
			});
		});
	}

	private SpotifyCard.Style style() {
		return new SpotifyCard.Style(cover.isOn(), progress.isOn(), (int) Math.round(maxWidth.get()), showClosed.isOn());
	}

	/** The buttons are drawn only while they can be clicked: with chat open. */
	private static boolean buttons(Minecraft mc) {
		return mc.gui.screen() instanceof ChatScreen;
	}

	@Override
	public void onTick() {
		NowPlaying now = NowPlaying.get();
		if (now == null) return;
		now.tick(true);
		Playback p = now.playback();
		if (announce.isOn() && p.hasTrack() && p.playing() && !p.sameSong(shown)) {
			NotificationCenter.post("Now playing", p.artists().isEmpty() ? p.track() : p.track() + " - " + p.artists());
		}
		if (p.hasTrack()) shown = p;
	}

	@Override
	protected int contentWidth(Minecraft mc) {
		return SpotifyCard.width(mc.font::width, SpotifyCard.Model.of(NowPlaying.get()), style(), buttons(mc));
	}

	@Override
	protected int contentHeight(Minecraft mc) {
		return SpotifyCard.height(mc.font::width, SpotifyCard.Model.of(NowPlaying.get()), style(), buttons(mc));
	}

	@Override
	protected void renderContent(GuiGraphicsExtractor g, Minecraft mc, Theme theme, int width, int height) {
		NowPlaying now = NowPlaying.get();
		if (now == null) return;
		SpotifyCard.Model model = SpotifyCard.Model.of(now);
		Playback p = model.playback();
		boolean buttons = buttons(mc);
		cardWidth = width;
		cardHeight = height;
		var art = cover.isOn() ? now.art().texture(MinecraftTextures.INSTANCE, p.artUrl()) : null;
		boolean loading = art == null && cover.isOn() && now.art().loading(p.artUrl());
		int hovered = -1;
		if (buttons) {
			double[] local = localPoint(mouseX, mouseY);
			if (local != null) hovered = SpotifyCard.buttonAt(model, style(), width, height, local[0], local[1]);
		}
		SpotifyCard.draw(canvas.wrap(g), theme, model, art, loading, style(), width, height, System.currentTimeMillis(), buttons, hovered);
	}

	/** A left click with chat open: true when it pressed one of the card's buttons. */
	public boolean click(double x, double y) {
		NowPlaying now = NowPlaying.get();
		if (!isEnabled() || now == null || !buttons(Minecraft.getInstance()) || cardWidth <= 0) return false;
		double[] local = localPoint(x, y);
		if (local == null) return false;
		int button = SpotifyCard.buttonAt(SpotifyCard.Model.of(now), style(), cardWidth, cardHeight, local[0], local[1]);
		if (button < 0) return false;
		now.control(SpotifyCard.action(button));
		return true;
	}
}
