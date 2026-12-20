package dev.snowballclient.client.lyrics;

import dev.snowballclient.client.gui.theme.Theme;
import dev.snowballclient.client.hud.GuiDraw;
import dev.snowballclient.client.spotify.Playback;
import dev.snowballclient.client.ui.Canvas;

import java.util.List;

/**
 * The Lyrics HUD bar, the same on every Minecraft version: a record that turns while the song plays,
 * the time, and the line being sung, word by word (sung words bright, the one being sung on a
 * highlight, the rest dim), scrolling smoothly as the line goes on. Or, when there are no words to
 * show, why.
 */
public final class LyricsBar {
	public static final int HEIGHT = 15;
	private static final int PAD = 4;

	private String scrolledLine = "";
	private float scroll;
	private long lastFrame;

	/** Why there are no words to show, or null when there are. */
	public static String message(LyricsSource source, Playback p) {
		return switch (source.state()) {
			case IDLE, LOADING -> "Finding lyrics...";
			case MISSING -> "No lyrics for this song";
			case FAILED -> "Could not reach the lyrics library";
			case READY -> {
				Lyrics l = source.lyrics();
				if (l.instrumental()) yield "Instrumental";
				if (!l.synced()) yield "Only untimed lyrics for this song";
				yield p.durationMs() <= 0 ? "Spotify is not sharing the song's time" : null;
			}
		};
	}

	/**
	 * @param position where the song is, in ms, moved by the Timing setting
	 * @param highlight the colour behind the word being sung
	 */
	public void draw(Canvas c, Theme theme, Playback p, LyricsSource source, long position, int highlight, int width, int height, long now) {
		int cy = height / 2;
		// A record: the accent disc, its hole, and a glint that turns while the song plays.
		GuiDraw.circle(c, PAD + 4, cy, 4, theme.accent());
		GuiDraw.circle(c, PAD + 4, cy, 1, 0xFF15121F);
		double turn = p.playing() ? now / 320.0 : 0.6;
		int gx = PAD + 4 + (int) Math.round(Math.cos(turn) * 2.6);
		int gy = cy + (int) Math.round(Math.sin(turn) * 2.6);
		c.fill(gx, gy, gx + 1, gy + 1, 0xCCFFFFFF);
		int textY = (height - 8) / 2;
		int left = PAD + 13;
		if (p.durationMs() > 0) {
			String clock = Playback.clock(p.progressAt(now));
			c.drawText(clock, left, textY, theme.mutedText(), true);
			left += c.textWidth(clock) + 5;
		}
		int right = width - PAD;
		String message = message(source, p);
		if (message != null) {
			drawClipped(c, message, left, textY, Theme.withAlpha(theme.mutedText(), 0.9f), left, right);
			return;
		}
		Lyrics l = source.lyrics();
		int li = l.lineAt(position);
		Lyrics.Line line = null;
		int sung = -1;
		if (li >= 0 && !l.lines().get(li).isBreak()) {
			line = l.lines().get(li);
			sung = Lyrics.wordAt(line, position);
		} else {
			// Between lines: the next line waits, dimmed.
			for (int i = li + 1; i < l.lines().size(); i++) {
				if (!l.lines().get(i).isBreak()) {
					line = l.lines().get(i);
					break;
				}
			}
		}
		if (line == null) {
			c.drawText("♪", left, textY, theme.mutedText(), true);
			return;
		}
		karaoke(c, theme, line, sung, highlight, left, right, textY, now);
	}

	/** The line's words: sung ones bright, the one being sung on a highlight, the rest dim. */
	private void karaoke(Canvas c, Theme theme, Lyrics.Line line, int sung, int highlight, int left, int right, int textY, long now) {
		List<Lyrics.Word> words = line.words();
		int room = right - left;
		int space = c.textWidth(" ");
		int[] xs = new int[words.size()];
		int[] ws = new int[words.size()];
		int total = 0;
		for (int i = 0; i < words.size(); i++) {
			xs[i] = total;
			ws[i] = c.textWidth(words.get(i).text());
			total += ws[i] + space;
		}
		total = Math.max(0, total - space);
		// Keep the word being sung a little left of the middle, scrolling smoothly as the line goes on.
		float target = sung < 0 ? 0 : Math.max(0, Math.min(total - room, xs[sung] + ws[sung] / 2f - room * 0.4f));
		float dt = lastFrame == 0 ? 1f : Math.min(1f, (now - lastFrame) / 1000f);
		lastFrame = now;
		if (!line.text().equals(scrolledLine)) {
			scrolledLine = line.text();
			scroll = target;
		} else {
			scroll += (target - scroll) * Math.min(1f, dt * 9f);
		}
		int shift = Math.round(scroll);
		int done = theme.text();
		int coming = Theme.withAlpha(theme.mutedText(), 0.75f);
		for (int i = 0; i < words.size(); i++) {
			int x = left + xs[i] - shift;
			if (x + ws[i] <= left || x >= right) continue;
			if (i == sung) {
				int px0 = Math.max(left, x - 3);
				int px1 = Math.min(right, x + ws[i] + 3);
				if (px1 > px0) GuiDraw.roundedRect(c, px0, textY - 2, px1 - px0, 12, 4, highlight);
				drawClipped(c, words.get(i).text(), x, textY, 0xFFFFFFFF, left, right);
			} else {
				drawClipped(c, words.get(i).text(), x, textY, i < sung ? done : coming, left, right);
			}
		}
	}

	/** Draws text cut to the letters that fit between {@code min} and {@code max}. */
	private static void drawClipped(Canvas c, String text, int x, int y, int argb, int min, int max) {
		int start = 0;
		while (start < text.length() && x < min) {
			x += c.textWidth(text.substring(start, start + 1));
			start++;
		}
		int end = text.length();
		while (end > start && x + c.textWidth(text.substring(start, end)) > max) end--;
		if (end > start) c.drawText(text.substring(start, end), x, y, argb, true);
	}
}
