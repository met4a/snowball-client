package dev.snowballclient.client.perf.text;

import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.network.chat.Style;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.StringDecomposer;

import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

/**
 * Turns text into a {@link TextLine} without Minecraft's bidirectional pass, which runs for every
 * string drawn although only text holding a right-to-left character can need it. Lines drawn again
 * with the same content give the same object, so what it remembers is still there the next frame.
 */
public final class TextLines {
	/** Lines kept per generation. Two generations are kept; a screen shows a few hundred at most. */
	static final int GENERATION = 1024;

	private static final TextLines RENDER_THREAD = new TextLines();

	private final Reader reader = new Reader();
	private boolean reading;
	private Map<Object, TextLine> recent = new HashMap<>();
	private Map<Object, TextLine> older = new HashMap<>();

	TextLines() {
	}

	/**
	 * @param rightToLeft whether the game's language is written right to left
	 * @return the line, or null when this text needs Minecraft's own reordering
	 */
	public static FormattedCharSequence of(FormattedText text, boolean rightToLeft) {
		if (rightToLeft) return null;
		// Text is also prepared on worker threads (loading signs, for one); those share nothing.
		return RenderSystem.isOnRenderThread() ? RENDER_THREAD.line(text) : unshared(text);
	}

	private static FormattedCharSequence unshared(FormattedText text) {
		Reader reader = new Reader().read(text);
		return reader == null ? null : reader.line();
	}

	FormattedCharSequence line(FormattedText text) {
		// Reading a component runs its code, which could ask for another line.
		if (reading) return unshared(text);
		reading = true;
		try {
			if (reader.read(text) == null) return null;
			return reader.count == 0 ? FormattedCharSequence.EMPTY : shared(reader);
		} finally {
			reading = false;
		}
	}

	private TextLine shared(Reader wanted) {
		TextLine line = recent.get(wanted);
		if (line != null) return line;
		line = older.remove(wanted);
		if (line == null) line = wanted.newLine();
		if (recent.size() >= GENERATION) {
			Map<Object, TextLine> dropped = older;
			older = recent;
			recent = dropped;
			recent.clear();
		}
		recent.put(line, line);
		return line;
	}

	/** Reads text into runs. Reusable, and usable as the key to look its line up with. */
	static final class Reader implements FormattedText.StyledContentConsumer<Boolean> {
		private static final Optional<Boolean> STOP = Optional.of(true);

		private String[] texts = new String[8];
		private Style[] styles = new Style[8];
		private int count;
		private int hash;
		private final StringBuilder pending = new StringBuilder();
		private Style pendingStyle;

		/** @return this, or null when the text holds something only vanilla's pass handles */
		Reader read(FormattedText text) {
			Arrays.fill(texts, 0, count, null);
			Arrays.fill(styles, 0, count, null);
			count = 0;
			pending.setLength(0);
			pendingStyle = null;
			if (text.visit(this, Style.EMPTY).isPresent()) return null;
			int h = count;
			for (int i = 0; i < count; i++) h = 31 * h + texts[i].hashCode();
			hash = h;
			return this;
		}

		@Override
		public Optional<Boolean> accept(Style style, String contents) {
			boolean codes = false;
			for (int i = 0, n = contents.length(); i < n; i++) {
				char c = contents.charAt(i);
				if (!leftToRight(c)) return STOP;
				if (c == '§') codes = true;
			}
			if (codes) {
				StringDecomposer.iterateFormatted(contents, style, this::character);
				flush();
			} else {
				add(contents, style);
			}
			return Optional.empty();
		}

		private boolean character(int position, Style style, int codepoint) {
			if (pendingStyle != style) {
				flush();
				pendingStyle = style;
			}
			pending.append((char) codepoint);
			return true;
		}

		private void flush() {
			if (pending.length() > 0) add(pending.toString(), pendingStyle);
			pending.setLength(0);
			pendingStyle = null;
		}

		/** Neighbouring pieces of the same style are one run, as in vanilla: an underline spans them. */
		private void add(String text, Style style) {
			if (text.isEmpty()) return;
			if (count > 0 && styles[count - 1].equals(style)) {
				texts[count - 1] += text;
				return;
			}
			if (count == texts.length) {
				texts = Arrays.copyOf(texts, count * 2);
				styles = Arrays.copyOf(styles, count * 2);
			}
			texts[count] = text;
			styles[count++] = style;
		}

		FormattedCharSequence line() {
			return count == 0 ? FormattedCharSequence.EMPTY : newLine();
		}

		TextLine newLine() {
			return new TextLine(Arrays.copyOf(texts, count), Arrays.copyOf(styles, count), hash);
		}

		@Override
		public int hashCode() {
			return hash;
		}

		/** Equal to the line it would make, so a map of lines can be searched without making one. */
		@Override
		public boolean equals(Object other) {
			if (!(other instanceof TextLine line) || line.hashCode() != hash || line.runs() != count) return false;
			for (int i = 0; i < count; i++) {
				if (!texts[i].equals(line.contents(i)) || !styles[i].equals(line.style(i))) return false;
			}
			return true;
		}
	}

	/**
	 * Characters that are certain not to need reordering. Right-to-left scripts and the marks that
	 * steer direction are left to vanilla, and so is anything outside the basic plane, because some
	 * right-to-left scripts live there.
	 */
	static boolean leftToRight(char c) {
		if (c < 0x0590) return true;
		if (c < 0x0900) return false;
		if (c < 0x200E) return true;
		if (c < 0x2010) return false;
		if (c < 0x202A) return true;
		if (c < 0x202F) return false;
		if (c < 0x2066) return true;
		if (c < 0x206A) return false;
		if (c < 0xD800) return true;
		if (c < 0xE000) return false;
		if (c < 0xFB1D) return true;
		if (c < 0xFE00) return false;
		if (c < 0xFE70) return true;
		return c >= 0xFF00;
	}
}
