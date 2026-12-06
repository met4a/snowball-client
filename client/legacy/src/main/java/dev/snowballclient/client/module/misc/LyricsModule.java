package dev.snowballclient.client.module.misc;

import dev.snowballclient.client.gui.theme.Theme;
import dev.snowballclient.client.hud.HudModule;
import dev.snowballclient.client.lyrics.LyricsBar;
import dev.snowballclient.client.lyrics.LyricsSource;
import dev.snowballclient.client.module.ModuleCategory;
import dev.snowballclient.client.module.setting.ColorSetting;
import dev.snowballclient.client.module.setting.NumberSetting;
import dev.snowballclient.client.spotify.NowPlaying;
import dev.snowballclient.client.spotify.Playback;
import dev.snowballclient.client.ui.Canvas;

/**
 * Minecraft 1.8.9's Lyrics: the same bar as the newer versions (the line being sung, word by word,
 * from the same song reader and lyrics library), with its colour, timing and width. The words that
 * float in the world and the song's title card are drawn by the newer versions' world renderer, which
 * 1.8.9 does not have, so they are not offered here.
 */
public final class LyricsModule extends HudModule {
	public final ColorSetting highlight = setting(new ColorSetting("highlight", "Highlight", "Behind the word being sung in the bar", 0xFF8B5CF6).presets(0xFF8B5CF6, 0xFF7FCBFF, 0xFF1DB954, 0xFFFF8AB5, 0xFFFFB627));
	public final NumberSetting offset = setting(new NumberSetting("offset", "Timing", "Moves the lyrics earlier or later if they drift from the song", 0, -2000, 2000, 100).unit("ms"));
	public final NumberSetting barWidth = setting(new NumberSetting("bar_width", "Bar width", "", 220, 140, 360, 10));

	private final LyricsSource source = new LyricsSource();
	private final LyricsBar bar = new LyricsBar();

	public LyricsModule() {
		super("lyrics", "Lyrics", "The words of the song Spotify is playing", ModuleCategory.MISC, 0.5, 0.0);
		alsoIn(ModuleCategory.VISUALS);
	}

	/** What Spotify is playing, or nothing. */
	private static Playback playback() {
		NowPlaying now = NowPlaying.get();
		return now == null ? Playback.NOTHING : now.playback();
	}

	@Override
	public void onTick() {
		NowPlaying now = NowPlaying.get();
		if (now == null) return;
		// Asks for the song itself, so the bar works with the Spotify HUD switched off.
		now.tick(true);
		source.want(now.playback(), System.currentTimeMillis());
	}

	@Override
	protected int contentWidth(Canvas c) {
		return playback().hasTrack() ? (int) Math.round(barWidth.get()) : 0;
	}

	@Override
	protected int contentHeight(Canvas c) {
		return LyricsBar.HEIGHT;
	}

	@Override
	protected void renderContent(Canvas c, Theme theme, int width, int height) {
		long now = System.currentTimeMillis();
		Playback p = playback();
		bar.draw(c, theme, p, source, p.progressAt(now) + Math.round(offset.get()), highlight.argb(), width, height, now);
	}
}
