package dev.snowballclient.client.spotify;

import dev.snowballclient.client.gui.theme.Theme;
import dev.snowballclient.client.hud.GuiDraw;
import dev.snowballclient.client.ui.Canvas;
import dev.snowballclient.client.ui.UiTexture;

import java.util.function.ToIntFunction;

/**
 * The now-playing card, the same on every Minecraft version: the cover (a soft pulse while it loads, a
 * note when there is none), the song with a playing or paused mark, "artist · album", and a row with
 * the time played, a bar and the song's length where the system says. With buttons (when the mouse is
 * free to click them: chat open, or the Spotify settings page), previous, play/pause and next take the
 * time played's place. When Spotify is closed or can't be read, a one-line card says so, or nothing is
 * shown, as the player chose.
 */
public final class SpotifyCard {
	public static final int PAD = 4;
	public static final int COVER = 24;
	private static final int LINE = 10;
	/** The small card's padding above and below its text. */
	private static final int LINE_PAD = 3;
	private static final int BAR = 2;
	private static final int MIN_TEXT = 60;
	/** The room the playing/paused mark takes at the end of the song's line. */
	private static final int MARK_W = 9;
	public static final int BUTTON = 11;
	private static final int BUTTON_GAP = 2;
	private static final int BUTTONS_W = BUTTON * 3 + BUTTON_GAP * 2;
	/** The time row needs this much text room, so its bar is never a sliver. */
	private static final int MIN_ROW = 96;
	private static final String SEPARATOR = " · ";

	/**
	 * What to show. {@code showClosed}: a one-line card while Spotify is closed or can't be read,
	 * instead of nothing.
	 */
	public record Style(boolean cover, boolean progress, int maxWidth, boolean showClosed) {
		public Style(boolean cover, boolean progress, int maxWidth) {
			this(cover, progress, maxWidth, false);
		}
	}

	/** Everything the card needs to know about the song, read once per frame. */
	public record Model(Playback playback, NowPlaying.Status status, String problem, boolean answered) {
		public static Model of(NowPlaying now) {
			if (now == null) return new Model(Playback.NOTHING, NowPlaying.Status.NOT_RUNNING, null, false);
			return new Model(now.playback(), now.status(), now.problem(), now.answered());
		}

		/** The card as 2.1.0 knew it: from the song and whether Spotify is open. */
		static Model of(Playback p, boolean appOpen) {
			return new Model(p, NowPlaying.status(null, appOpen, p), null, true);
		}

		/** Whether the card is the one-line kind: there is no song to show or control. */
		boolean line() {
			return status == NowPlaying.Status.NOT_RUNNING || status == NowPlaying.Status.UNAVAILABLE;
		}
	}

	private SpotifyCard() {
	}

	static String title(Playback p, boolean appOpen) {
		return p.hasTrack() ? p.track() : appOpen ? "Spotify" : "";
	}

	static String subtitle(Playback p) {
		if (!p.hasTrack()) return "Nothing playing";
		String who = join(p.artists(), p.album());
		return p.playing() || !who.isEmpty() ? who : "Paused";
	}

	/** "artist · album", leaving out whichever the system did not say. */
	static String join(String artists, String album) {
		if (artists.isEmpty()) return album;
		return album.isEmpty() ? artists : artists + SEPARATOR + album;
	}

	/** The small card's headline, in the main text colour, or "" when there is nothing to say. */
	static String lineText(Model m) {
		return switch (m.status()) {
			case NOT_RUNNING -> "Spotify isn't running";
			case UNAVAILABLE -> "Can't read Spotify";
			default -> "";
		};
	}

	/**
	 * The small card's lines: the headline, then, when Spotify can't be read, the reason on a line of
	 * its own, quieter, so the reason is never cut off behind the headline (only shortened if it is
	 * wider than the card).
	 */
	static String[] lineParts(ToIntFunction<String> textWidth, Model m, Style style) {
		String head = lineText(m);
		return m.status() == NowPlaying.Status.UNAVAILABLE && m.problem() != null ? new String[]{head, m.problem()} : new String[]{head};
	}

	private static boolean hidden(Model m, Style style) {
		return !m.answered() || (m.line() && !style.showClosed());
	}

	// ---- size ----

	/** Width in GUI units, or 0 when there is nothing to show. */
	public static int width(ToIntFunction<String> textWidth, Playback p, boolean appOpen, Style style) {
		return width(textWidth, Model.of(p, appOpen), style, false);
	}

	public static int width(ToIntFunction<String> textWidth, Model m, Style style, boolean buttons) {
		if (hidden(m, style)) return 0;
		if (m.line()) {
			int widest = 0;
			for (String part : lineParts(textWidth, m, style)) widest = Math.max(widest, textWidth.applyAsInt(part));
			return Math.min(Math.max(MIN_TEXT, style.maxWidth()), PAD * 2 + widest);
		}
		Playback p = m.playback();
		int text = Math.max(textWidth.applyAsInt(title(p, true)) + MARK_W, textWidth.applyAsInt(subtitle(p)));
		if (showRow(p, style, buttons)) text = Math.max(text, MIN_ROW);
		int left = textLeft(style);
		int max = Math.max(left + MIN_TEXT + PAD, style.maxWidth());
		return Math.min(max, left + Math.max(MIN_TEXT, text) + PAD);
	}

	public static int height(Playback p, Style style) {
		return height(text -> 0, Model.of(p, true), style, false);
	}

	public static int height(ToIntFunction<String> textWidth, Model m, Style style, boolean buttons) {
		// As tall as the HUD's text pills (14) for one line.
		if (m.line()) return LINE_PAD * 2 + LINE * lineParts(textWidth, m, style).length - 2;
		int text = PAD + LINE * 2 + (showRow(m.playback(), style, buttons) ? LINE : 0) + PAD - 1;
		return style.cover() ? Math.max(text, COVER + PAD * 2) : text;
	}

	private static int textLeft(Style style) {
		return PAD + (style.cover() ? COVER + 5 : 0);
	}

	private static boolean showBar(Playback p, Style style) {
		return style.progress() && p.hasTrack() && p.durationMs() > 0;
	}

	/** The row under the text: the bar and times, and the buttons when they can be clicked. */
	private static boolean showRow(Playback p, Style style, boolean buttons) {
		return buttons || showBar(p, style);
	}

	// ---- buttons ----

	/** Which button is at this point of a card of this size: 0 previous, 1 play/pause, 2 next, or -1. */
	public static int buttonAt(Model m, Style style, int w, int h, double x, double y) {
		if (m.line() || !m.answered()) return -1;
		int[] row = rowBox(m.playback(), style, w, h, true);
		if (y < row[1] || y >= row[1] + BUTTON) return -1;
		for (int i = 0; i < 3; i++) {
			int bx = row[0] + i * (BUTTON + BUTTON_GAP);
			if (x >= bx && x < bx + BUTTON) return i;
		}
		return -1;
	}

	public static NowPlaying.Action action(int button) {
		return switch (button) {
			case 0 -> NowPlaying.Action.PREVIOUS;
			case 2 -> NowPlaying.Action.NEXT;
			default -> NowPlaying.Action.PLAY_PAUSE;
		};
	}

	/** The row's left edge and top. */
	private static int[] rowBox(Playback p, Style style, int w, int h, boolean buttons) {
		return new int[]{textLeft(style), textTop(p, style, h, buttons) + LINE * 2};
	}

	private static int textTop(Playback p, Style style, int h, boolean buttons) {
		return showRow(p, style, buttons) ? PAD + 1 : (h - LINE * 2) / 2 + 1;
	}

	// ---- drawing ----

	/** @param coverLoading the song's cover is on its way: its square breathes rather than showing a note */
	public static void draw(Canvas c, Theme t, Playback p, UiTexture cover, boolean coverLoading, Style style, int w, int h, long now, boolean appOpen) {
		draw(c, t, Model.of(p, appOpen), cover, coverLoading, style, w, h, now, false, -1);
	}

	/**
	 * @param buttons draw previous, play/pause and next (only where they can be clicked)
	 * @param hovered the button under the mouse, or -1
	 */
	public static void draw(Canvas c, Theme t, Model m, UiTexture cover, boolean coverLoading, Style style, int w, int h, long now, boolean buttons, int hovered) {
		if (m.line()) {
			String[] parts = lineParts(c::textWidth, m, style);
			for (int i = 0; i < parts.length; i++) c.drawText(fit(c, parts[i], w - PAD * 2), PAD, LINE_PAD + i * LINE, i == 0 ? t.text() : t.mutedText(), true);
			return;
		}
		Playback p = m.playback();
		int left = textLeft(style);
		if (style.cover()) {
			int y = (h - COVER) / 2;
			if (cover != null) {
				c.drawTexture(cover, PAD, y, COVER, COVER, 0xFFFFFFFF);
				// A hairline of light on the cover's top edge, like the glass around it.
				c.fill(PAD, y, PAD + COVER, y + 1, 0x33FFFFFF);
			} else if (coverLoading) {
				float pulse = 0.5f + 0.5f * (float) Math.sin(now / 260.0);
				GuiDraw.roundedRect(c, PAD, y, COVER, COVER, 3, Theme.withAlpha(0xFFFFFFFF, 0.08f + 0.10f * pulse));
			} else {
				GuiDraw.roundedRect(c, PAD, y, COVER, COVER, 3, Theme.withAlpha(t.accent(), 0.22f));
				note(c, PAD + COVER / 2, y + COVER / 2, t.accent());
			}
		}
		int room = w - left - PAD;
		int top = textTop(p, style, h, buttons);
		c.drawText(fit(c, title(p, true), room - (p.hasTrack() ? MARK_W : 0)), left, top, t.text(), true);
		if (p.hasTrack()) mark(c, t, w - PAD - 6, top, p.playing(), now);
		// Always quiet: the mark beside the song says whether it plays.
		c.drawText(fit(c, subtitle(p), room), left, top + LINE, t.mutedText(), true);
		if (!showRow(p, style, buttons)) return;

		int rowY = top + LINE * 2;
		int barLeft = left;
		int barRight = left + room;
		if (buttons) {
			for (int i = 0; i < 3; i++) button(c, t, left + i * (BUTTON + BUTTON_GAP), rowY, i, p.playing(), i == hovered);
			barLeft = left + BUTTONS_W + 4;
		}
		if (!showBar(p, style)) return;
		String total = Playback.clock(p.durationMs());
		barRight -= c.textWidth(total) + 3;
		if (!buttons) {
			String played = Playback.clock(p.progressAt(now));
			c.drawText(played, left, rowY + 1, t.mutedText(), true);
			barLeft = left + c.textWidth(Playback.clock(p.durationMs())) + 3;
		}
		c.drawText(total, barRight + 3, rowY + 1, t.mutedText(), true);
		int barY = rowY + 4;
		if (barRight - barLeft < 8) return;
		c.fill(barLeft, barY, barRight, barY + BAR, Theme.withAlpha(0xFFFFFFFF, 0.14f));
		int done = Math.round((barRight - barLeft) * p.fraction(now));
		if (done > 0) c.fill(barLeft, barY, barLeft + done, barY + BAR, t.accent());
	}

	/**
	 * Playing: three small bars that move. Paused: the same bars standing still, quieter. Not a pause
	 * sign (that is what a button looks like, and this is not one), and not flat (three dots read as
	 * text that was cut short).
	 */
	private static void mark(Canvas c, Theme t, int x, int y, boolean playing, long now) {
		for (int i = 0; i < 3; i++) {
			int bar = playing ? 2 + (int) Math.round(2.5 + 2.5 * Math.sin(now / 170.0 + i * 2.1)) : PAUSED_BARS[i];
			c.fill(x + i * 2, y + 7 - bar, x + i * 2 + 1, y + 7, playing ? t.accent() : t.mutedText());
		}
	}

	private static final int[] PAUSED_BARS = {3, 5, 2};

	/** One of the three buttons: 0 previous, 1 play/pause (the pause sign while playing), 2 next. */
	private static void button(Canvas c, Theme t, int x, int y, int which, boolean playing, boolean hover) {
		GuiDraw.roundedRect(c, x, y, BUTTON, BUTTON, 3, Theme.withAlpha(0xFFFFFFFF, hover ? 0.22f : 0.08f));
		int colour = hover ? t.text() : Theme.lerpColor(t.mutedText(), t.text(), 0.5f);
		int cx = x + BUTTON / 2;
		int cy = y + BUTTON / 2;
		switch (which) {
			case 0 -> {
				// The mirror of next: bar, then the triangle pointing at it, centred.
				c.fill(cx - 2, cy - 3, cx - 1, cy + 4, colour);
				triangle(c, cx - 1, cy, false, colour);
			}
			case 2 -> {
				triangle(c, cx - 2, cy, true, colour);
				c.fill(cx + 2, cy - 3, cx + 3, cy + 4, colour);
			}
			default -> {
				if (playing) {
					c.fill(cx - 2, cy - 3, cx, cy + 4, colour);
					c.fill(cx + 1, cy - 3, cx + 3, cy + 4, colour);
				} else {
					triangle(c, cx - 1, cy, true, colour);
				}
			}
		}
	}

	/** A 4-wide, 7-tall triangle whose flat side is at {@code x}, pointing right or left. */
	private static void triangle(Canvas c, int x, int cy, boolean right, int argb) {
		for (int k = 0; k < 4; k++) {
			int col = right ? x + k : x + 3 - k;
			c.fill(col, cy - 3 + k, col + 1, cy + 4 - k, argb);
		}
	}

	/** A quaver drawn from fills: a head, a stem and a flag. */
	private static void note(Canvas c, int cx, int cy, int argb) {
		GuiDraw.circle(c, cx - 2, cy + 4, 3, argb);
		c.fill(cx, cy - 6, cx + 1, cy + 4, argb);
		c.fill(cx + 1, cy - 6, cx + 4, cy - 5, argb);
		c.fill(cx + 3, cy - 5, cx + 5, cy - 3, argb);
	}

	private static final String[] FIT_TEXT = new String[4];
	private static final int[] FIT_ROOM = new int[4];
	private static final String[] FIT_OUT = new String[4];
	private static int fitNext;

	/** Trims text to the room with "..."; the last answers are kept, so each frame costs nothing. */
	static String fit(Canvas c, String text, int room) {
		for (int i = 0; i < FIT_TEXT.length; i++) {
			if (FIT_ROOM[i] == room && text.equals(FIT_TEXT[i])) return FIT_OUT[i];
		}
		String out = trim(c, text, room);
		int slot = fitNext;
		fitNext = (fitNext + 1) % FIT_TEXT.length;
		FIT_TEXT[slot] = text;
		FIT_ROOM[slot] = room;
		FIT_OUT[slot] = out;
		return out;
	}

	private static String trim(Canvas c, String text, int room) {
		if (c.textWidth(text) <= room) return text;
		String dots = "...";
		int end = text.length();
		while (end > 0 && c.textWidth(text.substring(0, end) + dots) > room) end--;
		return end <= 0 ? "" : text.substring(0, end).stripTrailing() + dots;
	}
}
