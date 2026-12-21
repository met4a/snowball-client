package dev.snowballclient.client.perf.text;

import com.mojang.blaze3d.platform.GlStateManager;
import dev.snowballclient.client.perf.ClientTicks;
import net.minecraft.client.texture.TextureManager;
import net.minecraft.util.Identifier;
import org.lwjgl.opengl.GL11;

import java.util.Arrays;
import java.util.HashMap;
import java.util.Iterator;
import java.util.Locale;
import java.util.Map;
import java.util.function.IntFunction;

/**
 * Text on Minecraft 1.8.9 that stays the same from frame to frame, kept as OpenGL display lists. The game
 * draws every letter with a dozen OpenGL calls of its own; a line that has been drawn a few times is
 * recorded here once, letter for letter the way the game places them, and then drawn with one call.
 *
 * <p>Left to the game: random (§k), underlined and struck-through text, and lines that mix letters from
 * several font pictures. The game resets bold and italic once per call, not per layer or wrapped line, so a
 * style left on at the end of one carries into the next; a line is kept apart by the style it starts with,
 * and leaves behind the style and colour the game would. One per font, render thread only.
 */
public final class TextLists {
	public static final int BOLD = 1;
	public static final int ITALIC = 2;

	/** Counters and coordinates change too often for a list to pay off. */
	private static final int RECORD_AFTER = 8;
	private static final int FORGET_AFTER_TICKS = 200;
	private static final int SWEEP_EVERY_TICKS = 100;
	/** Colours and shadows of one text kept apart; a text that cycles through more is drawn by the game. */
	private static final int MOST_VARIANTS = 8;
	private static final int MOST_QUADS = 1024;
	private static final char CODE = 167;
	private static final String CODES = "0123456789abcdefklmnor";
	private static final int WHOLE_ALPHA = 0xFF000000;

	/** The parts of the game's font a line is built from. {@code glyphs} is the order of the letters in its picture. */
	public record Font(String glyphs, int[] widths, byte[] sizes, int[] colors, Identifier picture, IntFunction<Identifier> page, TextureManager textures) {
	}

	private static final class Line {
		final boolean shadow;
		final int color;
		/** {@link #BOLD} and {@link #ITALIC} as the line starts. */
		final int style;
		final Line next;
		int uses;
		int lastTick;
		/** The display list, or 0 while there is none. */
		int list;
		boolean gameDraws;
		Identifier texture;
		int width;
		int lastColor;
		int endStyle;
		/** The colour of the line's last colour code, which the game keeps for its next wrapped line, or -1. */
		int endColor;

		Line(boolean shadow, int color, int style, Line next) {
			this.shadow = shadow;
			this.color = color;
			this.style = style;
			this.next = next;
		}
	}

	/** Where each letter is in the font's picture, or -1; the same for every font. */
	private static short[] order;
	/** Goes up whenever a font changes, for whatever else depends on the width of letters. */
	private static int version;

	private final Map<String, Line> lines = new HashMap<>();
	private int lastSweep;
	private int endStyle;
	private int endColor;

	// The line being recorded.
	private final float[] quads = new float[MOST_QUADS * 8];
	private final int[] quadColors = new int[MOST_QUADS];
	private int count;

	/**
	 * Draws the line if it has been recorded.
	 *
	 * @param style {@link #BOLD} and {@link #ITALIC} as the game has them on when the line starts
	 * @return how far the pen moved, or -1 when the game has to draw this one
	 */
	public int draw(Font font, String text, float x, float y, int color, boolean shadow, boolean unicode, int style) {
		int tick = ClientTicks.now();
		if (tick - lastSweep >= SWEEP_EVERY_TICKS) sweep(tick);
		if ((color & 0xFC000000) == 0) color |= WHOLE_ALPHA;
		if (shadow) color = (color & 0xFCFCFC) >> 2 | color & WHOLE_ALPHA;
		// Without colour codes the list holds no colours, so one serves every colour and every step of a fade.
		boolean coloured = text.indexOf(CODE) >= 0;
		Line line = find(text, shadow, coloured ? color : 0, style);
		if (line == null) return -1;
		line.lastTick = tick;
		if (line.list == 0 && (line.gameDraws || ++line.uses < RECORD_AFTER || !record(line, font, text, color, shadow, unicode))) return -1;
		endStyle = line.endStyle;
		endColor = line.endColor;
		font.textures().bindTexture(line.texture);
		color(color);
		GlStateManager.pushMatrix();
		GlStateManager.translate(x, y, 0F);
		GlStateManager.callList(line.list);
		GlStateManager.popMatrix();
		if (coloured) {
			// The list changed the colour behind the state manager's back.
			GlStateManager.clearColor();
			color(line.lastColor);
		}
		return line.width;
	}

	/** After {@link #draw} drew a line: the styles still on at its end. */
	public int endStyle() {
		return endStyle;
	}

	/** After {@link #draw} drew a line: the colour the game would now keep for a next wrapped line, or -1 to keep it as it is. */
	public int endColor() {
		return endColor;
	}

	private Line find(String text, boolean shadow, int color, int style) {
		Line first = lines.get(text);
		int variants = 0;
		for (Line line = first; line != null; line = line.next) {
			if (line.shadow == shadow && line.color == color && line.style == style) return line;
			variants++;
		}
		if (variants >= MOST_VARIANTS) return null;
		Line line = new Line(shadow, color, style, first);
		lines.put(text, line);
		return line;
	}

	private static void color(int argb) {
		GlStateManager.color((argb >> 16 & 0xFF) / 255F, (argb >> 8 & 0xFF) / 255F, (argb & 0xFF) / 255F, (argb >>> 24) / 255F);
	}

	private boolean record(Line line, Font font, String text, int color, boolean shadow, boolean unicode) {
		if (!layOut(line, font, text, color, shadow, unicode) || GL11.glGetInteger(GL11.GL_LIST_INDEX) != 0) {
			line.gameDraws = true;
			return false;
		}
		// Loads the texture now if this is its first use, which must not happen inside the list.
		font.textures().bindTexture(line.texture);
		boolean coloured = text.indexOf(CODE) >= 0;
		line.list = GL11.glGenLists(1);
		GL11.glNewList(line.list, GL11.GL_COMPILE);
		GL11.glBegin(GL11.GL_QUADS);
		for (int i = 0; i < count; i++) {
			if (coloured) {
				int c = quadColors[i];
				GL11.glColor4f((c >> 16 & 0xFF) / 255F, (c >> 8 & 0xFF) / 255F, (c & 0xFF) / 255F, (c >>> 24) / 255F);
			}
			int q = i * 8;
			float left = quads[q], top = quads[q + 1], right = quads[q + 2], slant = quads[q + 3];
			float u0 = quads[q + 4], v0 = quads[q + 5], u1 = quads[q + 6], v1 = quads[q + 7];
			GL11.glTexCoord2f(u0, v0);
			GL11.glVertex3f(left + slant, top, 0F);
			GL11.glTexCoord2f(u0, v1);
			GL11.glVertex3f(left - slant, top + 7.99F, 0F);
			GL11.glTexCoord2f(u1, v1);
			GL11.glVertex3f(right - slant, top + 7.99F, 0F);
			GL11.glTexCoord2f(u1, v0);
			GL11.glVertex3f(right + slant, top, 0F);
		}
		GL11.glEnd();
		GL11.glEndList();
		return true;
	}

	/** Places the letters as the game's font does. @return false when the game has to draw this line itself */
	private boolean layOut(Line line, Font font, String text, int color, boolean shadow, boolean unicode) {
		count = 0;
		line.texture = null;
		int pen = 0;
		int current = color;
		line.endColor = -1;
		boolean bold = (line.style & BOLD) != 0;
		boolean italic = (line.style & ITALIC) != 0;
		float step = unicode ? 0.5F : 1F;
		// The game reads codes from the whole line lower-cased in English, where a dotted capital I becomes two
		// characters, so after one it reads each code one place late. Recording is rare enough for the copy.
		String lower = text.toLowerCase(Locale.ENGLISH);
		for (int i = 0; i < text.length(); i++) {
			char c = text.charAt(i);
			if (c == CODE && i + 1 < text.length()) {
				int code = CODES.indexOf(lower.charAt(++i));
				if (code < 16) {
					bold = italic = false;
					int index = (code < 0 ? 15 : code) + (shadow ? 16 : 0);
					line.endColor = font.colors()[index];
					current = line.endColor | color & WHOLE_ALPHA;
				} else if (code == 17) {
					bold = true;
				} else if (code == 20) {
					italic = true;
				} else if (code == 21) {
					bold = italic = false;
					current = color;
				} else {
					return false;
				}
				continue;
			}
			int glyph = font.glyphs().indexOf(c);
			// The game pulls the shadow of letters from the Unicode pictures back by one step.
			float back = shadow && (c == 0 || glyph == -1 || unicode) ? step : 0F;
			float advance;
			if (c == ' ') {
				advance = 4F;
			} else {
				boolean fromPicture = glyph != -1 && !unicode;
				Identifier texture = fromPicture ? font.picture() : font.page().apply(c / 256);
				if (fromPicture || font.sizes()[c] != 0) {
					if (line.texture == null) line.texture = texture;
					else if (!line.texture.equals(texture)) return false;
				}
				advance = quad(font, c, glyph, fromPicture, pen - back, -back, italic, current);
				if (bold) quad(font, c, glyph, fromPicture, pen + step - back, -back, italic, current);
				if (count >= MOST_QUADS - 2) return false;
			}
			if (bold) advance++;
			pen += (int) advance;
		}
		line.width = pen;
		line.lastColor = current;
		line.endStyle = (bold ? BOLD : 0) | (italic ? ITALIC : 0);
		return count > 0;
	}

	private float quad(Font font, char c, int glyph, boolean fromPicture, float x, float y, boolean italic, int color) {
		if (fromPicture) {
			int u = glyph % 16 * 8;
			int v = glyph / 16 * 8;
			int width = font.widths()[glyph];
			float span = width - 0.01F - 1F;
			add(x, y, x + span, italic, u / 128F, v / 128F, (u + span) / 128F, (v + 7.99F) / 128F, color);
			return width;
		}
		if (font.sizes()[c] == 0) return 0F;
		float start = font.sizes()[c] >>> 4;
		float end = (font.sizes()[c] & 15) + 1;
		float u = c % 16 * 16 + start;
		float v = (c & 255) / 16 * 16;
		float span = end - start - 0.02F;
		add(x, y, x + span / 2F, italic, u / 256F, v / 256F, (u + span) / 256F, (v + 15.98F) / 256F, color);
		return (end - start) / 2F + 1F;
	}

	private void add(float left, float top, float right, boolean italic, float u0, float v0, float u1, float v1, int color) {
		int q = count * 8;
		quads[q] = left;
		quads[q + 1] = top;
		quads[q + 2] = right;
		quads[q + 3] = italic ? 1F : 0F;
		quads[q + 4] = u0;
		quads[q + 5] = v0;
		quads[q + 6] = u1;
		quads[q + 7] = v1;
		quadColors[count++] = color;
	}

	private void sweep(int tick) {
		lastSweep = tick;
		for (Iterator<Line> it = lines.values().iterator(); it.hasNext(); ) {
			Line first = it.next();
			boolean used = false;
			for (Line line = first; line != null; line = line.next) used |= tick - line.lastTick < FORGET_AFTER_TICKS;
			if (used) continue;
			delete(first);
			it.remove();
		}
	}

	/** {@code glyphs.indexOf(c)}, which the game asks for every letter it measures. */
	public static int indexOf(String glyphs, char c) {
		if (order == null) {
			short[] built = new short[Character.MAX_VALUE + 1];
			Arrays.fill(built, (short) -1);
			for (int i = glyphs.length() - 1; i >= 0; i--) built[glyphs.charAt(i)] = (short) i;
			order = built;
		}
		return order[c];
	}

	public static int version() {
		return version;
	}

	/** The font's letters changed, whether or not any lists were kept. */
	public static void fontChanged() {
		version++;
	}

	/** The font itself changed: another resource pack or language. */
	public void clear() {
		fontChanged();
		lines.values().forEach(TextLists::delete);
		lines.clear();
	}

	private static void delete(Line first) {
		for (Line line = first; line != null; line = line.next) if (line.list != 0) GL11.glDeleteLists(line.list, 1);
	}
}
