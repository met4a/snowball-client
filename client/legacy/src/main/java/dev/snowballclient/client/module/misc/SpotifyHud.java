package dev.snowballclient.client.module.misc;

import dev.snowballclient.client.gui.theme.Theme;
import dev.snowballclient.client.hud.HudModule;
import dev.snowballclient.client.hud.NotificationCenter;
import dev.snowballclient.client.module.ModuleCategory;
import dev.snowballclient.client.module.setting.BooleanSetting;
import dev.snowballclient.client.module.setting.NumberSetting;
import dev.snowballclient.client.platform.LegacyTextures;
import dev.snowballclient.client.spotify.NowPlaying;
import dev.snowballclient.client.spotify.Playback;
import dev.snowballclient.client.spotify.SpotifyCard;
import dev.snowballclient.client.ui.Canvas;

/** Minecraft 1.8.9's Spotify HUD: the same card as the newer versions, read the same way. */
public final class SpotifyHud extends HudModule {
	public final BooleanSetting cover = setting(new BooleanSetting("cover", "Album cover", "Show the album cover of the song playing", true));
	public final BooleanSetting progress = setting(new BooleanSetting("progress", "Progress bar", "How far through the song, where the system says", true));
	public final BooleanSetting announce = setting(new BooleanSetting("announce", "Announce new songs", "A notification when the song changes", false));
	public final BooleanSetting showClosed = setting(new BooleanSetting("show_closed", "When Spotify is closed", "Say so in one line instead of hiding the card", true));
	public final NumberSetting maxWidth = setting(new NumberSetting("max_width", "Width", "Widest the card gets before names are shortened", 170, 100, 300, 10));

	private Playback shown = Playback.NOTHING;

	public SpotifyHud() {
		// Below Keystrokes (left, middle) and above the Toggle Sprint label (left, bottom). At 0.62 the
		// card sat under the CPS tiles.
		super("spotify", "Spotify", "The song Spotify is playing", ModuleCategory.MISC, 0.0, 0.83);
	}

	private SpotifyCard.Style style() {
		return new SpotifyCard.Style(cover.isOn(), progress.isOn(), (int) Math.round(maxWidth.get()), showClosed.isOn());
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
	protected int contentWidth(Canvas c) {
		return SpotifyCard.width(c::textWidth, SpotifyCard.Model.of(NowPlaying.get()), style(), false);
	}

	@Override
	protected int contentHeight(Canvas c) {
		return SpotifyCard.height(c::textWidth, SpotifyCard.Model.of(NowPlaying.get()), style(), false);
	}

	@Override
	protected void renderContent(Canvas c, Theme theme, int width, int height) {
		NowPlaying now = NowPlaying.get();
		if (now == null) return;
		SpotifyCard.Model model = SpotifyCard.Model.of(now);
		Playback p = model.playback();
		var art = cover.isOn() ? now.art().texture(LegacyTextures.INSTANCE, p.artUrl()) : null;
		boolean loading = art == null && cover.isOn() && now.art().loading(p.artUrl());
		// 1.8.9 has no click hook on its chat screen, so the buttons are on the Spotify settings page only.
		SpotifyCard.draw(c, theme, model, art, loading, style(), width, height, System.currentTimeMillis(), false, -1);
	}
}
