package dev.snowballclient.client.module.misc;

import dev.snowballclient.client.gui.theme.Theme;
import dev.snowballclient.client.hud.HudModule;
import dev.snowballclient.client.lyrics.Lyrics;
import dev.snowballclient.client.lyrics.LyricsBar;
import dev.snowballclient.client.lyrics.LyricsSource;
import dev.snowballclient.client.module.ModuleCategory;
import dev.snowballclient.client.module.setting.BooleanSetting;
import dev.snowballclient.client.module.setting.ChoiceSetting;
import dev.snowballclient.client.module.setting.ColorSetting;
import dev.snowballclient.client.module.setting.NumberSetting;
import dev.snowballclient.client.platform.GuiCanvas;
import dev.snowballclient.client.spotify.NowPlaying;
import dev.snowballclient.client.spotify.Playback;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;

import java.util.List;

/**
 * The words of the song Spotify is playing, in time with it: a bar on the HUD with the line being
 * sung, word by word, and each word floating up in the world (around you or in the sky) as it is
 * sung. The song comes from the same reader as the Spotify HUD, which need not be on; the words come
 * from {@link LyricsSource}.
 */
public final class LyricsModule extends HudModule {
	public static final String OFF = "off";
	public static final String AROUND = "around_you";
	public static final String SKY = "in_the_sky";
	private static final int HEIGHT = LyricsBar.HEIGHT;

	public final BooleanSetting bar = setting(new BooleanSetting("bar", "Lyrics bar", "The line being sung on the HUD, word by word", true));
	public final ChoiceSetting words = setting(new ChoiceSetting("words", "Floating words", "Each word appears in the world as it is sung", AROUND, List.of(OFF, AROUND, SKY)));
	public final BooleanSetting titleCard = setting(new BooleanSetting("title_card", "Now playing card", "The song and artist float in front of you when a song starts", true));
	public final ColorSetting color = setting(new ColorSetting("color", "Word colour", "", 0xFFE2D1FF).presets(0xFFE2D1FF, 0xFFFFFFFF, 0xFF7FCBFF, 0xFFFFD166, 0xFFFF8AB5, 0xFF6FE3C4));
	public final ColorSetting highlight = setting(new ColorSetting("highlight", "Highlight", "Behind the word being sung in the bar", 0xFF8B5CF6).presets(0xFF8B5CF6, 0xFF7FCBFF, 0xFF1DB954, 0xFFFF8AB5, 0xFFFFB627));
	public final NumberSetting size = setting(new NumberSetting("size", "Word size", "How big the floating words are", 1.0, 0.5, 2.0, 0.1));
	public final NumberSetting offset = setting(new NumberSetting("offset", "Timing", "Moves the lyrics earlier or later if they drift from the song", 0, -2000, 2000, 100).unit("ms"));
	public final NumberSetting barWidth = setting(new NumberSetting("bar_width", "Bar width", "", 220, 140, 360, 10));

	private final LyricsSource source = new LyricsSource();
	private final GuiCanvas canvas = new GuiCanvas();
	/** The bar itself, shared with 1.8.9 (lyrics/LyricsBar). */
	private final LyricsBar barView = new LyricsBar();

	public LyricsModule() {
		super("lyrics", "Lyrics", "The words of the song Spotify is playing", ModuleCategory.MISC, 0.5, 0.0);
		alsoIn(ModuleCategory.VISUALS);
	}

	@Override
	public void onTick() {
		NowPlaying now = NowPlaying.get();
		if (now == null) return;
		now.tick(true);
		source.want(now.playback(), System.currentTimeMillis());
	}

	/** What Spotify is playing, or nothing. */
	public Playback playback() {
		NowPlaying now = NowPlaying.get();
		return now == null ? Playback.NOTHING : now.playback();
	}

	/** The song's lyrics once found; NONE while looking or when there are none. */
	public Lyrics lyrics() {
		return source.state() == LyricsSource.State.READY ? source.lyrics() : Lyrics.NONE;
	}

	/** Where the song is, in ms, moved by the Timing setting. */
	public long position(long now) {
		return playback().progressAt(now) + Math.round(offset.get());
	}

	/** Whether the lyrics can follow the song: they are timed and the player says where the song is. */
	public boolean timed() {
		return lyrics().synced() && playback().durationMs() > 0;
	}

	@Override
	protected int contentWidth(Minecraft mc) {
		return bar.isOn() && playback().hasTrack() ? (int) Math.round(barWidth.get()) : 0;
	}

	@Override
	protected int contentHeight(Minecraft mc) {
		return HEIGHT;
	}

	@Override
	protected void renderContent(GuiGraphicsExtractor g, Minecraft mc, Theme theme, int width, int height) {
		long now = System.currentTimeMillis();
		barView.draw(canvas.wrap(g), theme, playback(), source, position(now), highlight.argb(), width, height, now);
	}
}
