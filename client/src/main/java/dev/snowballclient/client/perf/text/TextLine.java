package dev.snowballclient.client.perf.text;

import net.minecraft.client.gui.Font;
import net.minecraft.network.chat.FontDescription;
import net.minecraft.network.chat.Style;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.FormattedCharSink;
import net.minecraft.util.StringDecomposer;

/**
 * One line of left-to-right text, ready to draw: runs of characters that share a style. It stands in
 * for the sequence Minecraft would build, gives the same characters in the same order, and because
 * it never changes it can also remember its own width and glyph layouts.
 */
public final class TextLine implements FormattedCharSequence {
	/** Layouts remembered per line: a line is rarely drawn in more colours or places than this. */
	private static final int LAYOUTS = 4;
	/** Raised whenever fonts are reloaded: glyphs laid out before then point at a texture that is gone. */
	private static int fontGeneration;

	private final String[] texts;
	private final Style[] styles;
	private final int hash;
	private final boolean steady;

	private Layout[] layouts;
	private int nextLayout;
	private Font widthFont;
	private int widthGeneration;
	private int width;

	/** Everything the layout depends on besides the characters. Immutable. */
	private record Layout(Font font, float x, float y, int color, int background, int kind, int generation, CachedText text) {
	}

	TextLine(String[] texts, Style[] styles, int hash) {
		this.texts = texts;
		this.styles = styles;
		this.hash = hash;
		boolean same = true;
		for (Style style : styles) {
			// "Obfuscated" text picks new random glyphs every time, and a player head or sprite used as a
			// character can change its picture later: those are laid out afresh, as in vanilla.
			if (style.isObfuscated() || !(style.getFont() instanceof FontDescription.Resource)) same = false;
		}
		this.steady = same;
	}

	public static void fontsChanged() {
		fontGeneration++;
	}

	int runs() {
		return texts.length;
	}

	String contents(int run) {
		return texts[run];
	}

	Style style(int run) {
		return styles[run];
	}

	@Override
	public boolean accept(FormattedCharSink output) {
		for (int i = 0; i < texts.length; i++) {
			if (!StringDecomposer.iterate(texts[i], styles[i], output)) return false;
		}
		return true;
	}

	/** Which of the font's layouts this is: part of what {@link #layout} looks up. */
	public static int kind(boolean shadow, boolean includeEmpty) {
		return (shadow ? 1 : 0) | (includeEmpty ? 2 : 0);
	}

	/** The eight copies around a glowing sign's letters. */
	public static final int OUTLINE = 4;

	/** The layout made earlier with exactly these arguments, or null. */
	public Font.PreparedText layout(Font font, float x, float y, int color, int background, int kind) {
		Layout[] known = layouts;
		if (known == null) return null;
		for (Layout l : known) {
			if (l != null && l.x == x && l.y == y && l.color == color && l.background == background && l.kind == kind
					&& l.font == font && l.generation == fontGeneration) return l.text;
		}
		return null;
	}

	public void remember(Font font, float x, float y, int color, int background, int kind, Font.PreparedText text) {
		if (!steady) return;
		if (layouts == null) layouts = new Layout[LAYOUTS];
		layouts[nextLayout] = new Layout(font, x, y, color, background, kind, fontGeneration, new CachedText(text));
		nextLayout = (nextLayout + 1) % LAYOUTS;
	}

	/** The width measured earlier with this font, or -1. */
	public int width(Font font) {
		return widthFont == font && widthGeneration == fontGeneration ? width : -1;
	}

	public void rememberWidth(Font font, int width) {
		if (!steady) return;
		this.width = width;
		widthGeneration = fontGeneration;
		widthFont = font;
	}

	@Override
	public int hashCode() {
		return hash;
	}

	@Override
	public boolean equals(Object other) {
		if (this == other) return true;
		if (!(other instanceof TextLine line) || line.hash != hash || line.texts.length != texts.length) return false;
		for (int i = 0; i < texts.length; i++) {
			if (!texts[i].equals(line.texts[i]) || !styles[i].equals(line.styles[i])) return false;
		}
		return true;
	}
}
