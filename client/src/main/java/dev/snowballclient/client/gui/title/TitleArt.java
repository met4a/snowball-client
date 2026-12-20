package dev.snowballclient.client.gui.title;

import dev.snowballclient.client.gui.theme.Theme;
import dev.snowballclient.client.ui.Textures;
import dev.snowballclient.client.ui.UiTexture;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.LinearGradientPaint;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.List;

/**
 * The main menu's painted pieces as textures, made once for a window size and menu colour and kept
 * until either changes or a world is joined ({@link #release}). Render thread only.
 */
public final class TitleArt {
	/** How far past the window's edges the hill is painted, so zooming out never shows where it ends. */
	public static final float HILL_MARGIN = 1f / Turntable.MIN_ZOOM;
	/** Flake diameters in GUI units, for the sizes {@link Snowfall} asks for. */
	private static final float[] FLAKES = {1.2f, 1.8f, 2.8f};

	private static Textures source;
	private static final List<UiTexture> MADE = new ArrayList<>();
	private static double density;
	private static int width;
	private static int height;
	private static int centre;
	private static int ground;
	private static int accent;

	public static UiTexture night;
	public static UiTexture side;
	public static UiTexture halo;
	public static UiTexture hill;
	public static UiTexture shadow;
	public static UiTexture mark;
	public static UiTexture markDents;
	public static UiTexture roller;
	public static UiTexture rollerDents;
	public static final UiTexture[] FLAKE = new UiTexture[FLAKES.length];

	private TitleArt() {
	}

	@FunctionalInterface
	private interface Painter {
		void paint(Graphics2D g, int width, int height);
	}

	/**
	 * Paints everything again if the window or the colours changed since it was last painted.
	 *
	 * @param c the x the player stands at, {@code g} the y of the ground there, in GUI units
	 */
	public static void prepare(Textures textures, double d, int w, int h, int c, int g, float unit, int markSize, int rollerSize, int accentColour) {
		if (source == textures && hill != null && density == d && width == w && height == h && centre == c && ground == g && accent == accentColour) return;
		release();
		source = textures;
		density = d;
		width = w;
		height = h;
		centre = c;
		ground = g;
		accent = accentColour;
		night = make("night", 1, px(h), TitleArt::night);
		side = make("side", px(w * 0.55f), 1, TitleArt::side);
		halo = make("halo", px(unit * 2.5f), px(unit * 2.9f), (p, pw, ph) -> Scenery.halo(p, pw, ph, accentColour));
		hill = make("hill", px(w * HILL_MARGIN), px((h - g) * HILL_MARGIN + unit * 0.3f),
				(p, pw, ph) -> Scenery.hill(p, pw, ph, (float) (c * HILL_MARGIN * d), (float) (w * 2 * d), (float) (w * d), accentColour));
		shadow = make("shadow", px(unit * 1.1f), px(unit * 0.26f), Scenery::shadow);
		mark = make("mark", px(markSize), px(markSize), (p, pw, ph) -> Scenery.ball(p, pw, accentColour));
		markDents = make("mark_dents", px(markSize), px(markSize), (p, pw, ph) -> Scenery.marks(p, pw, accentColour));
		roller = make("roller", px(rollerSize), px(rollerSize), (p, pw, ph) -> Scenery.ball(p, pw, accentColour));
		rollerDents = make("roller_dents", px(rollerSize), px(rollerSize), (p, pw, ph) -> Scenery.marks(p, pw, accentColour));
		for (int i = 0; i < FLAKES.length; i++) FLAKE[i] = make("flake_" + i, px(FLAKES[i]), px(FLAKES[i]), (p, pw, ph) -> Scenery.flake(p, pw));
	}

	private static int px(float units) {
		return Math.max(1, (int) Math.round(units * density));
	}

	private static UiTexture make(String name, int w, int h, Painter painter) {
		BufferedImage image = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
		Graphics2D g = image.createGraphics();
		try {
			g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
			g.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
			painter.paint(g, w, h);
		} finally {
			g.dispose();
		}
		UiTexture texture = source.upload("dynamic/title/" + name, w, h, image.getRGB(0, 0, w, h, null, 0, w));
		MADE.add(texture);
		return texture;
	}

	/** Night over the whole window: deepest at the top and bottom, where there is text. */
	private static void night(Graphics2D g, int w, int h) {
		g.setPaint(new LinearGradientPaint(0, 0, 0, Math.max(2, h), new float[]{0f, 0.45f, 1f}, new Color[]{night(0.62f), night(0.40f), night(0.74f)}));
		g.fillRect(0, 0, w, h);
	}

	/** Deeper night behind the list on the left. */
	private static void side(Graphics2D g, int w, int h) {
		g.setPaint(new LinearGradientPaint(0, 0, Math.max(2, w), 0, new float[]{0f, 0.45f, 1f}, new Color[]{night(0.62f), night(0.40f), night(0f)}));
		g.fillRect(0, 0, w, h);
	}

	private static Color night(float alpha) {
		return new Color(Theme.withAlpha(Theme.NIGHT, alpha), true);
	}

	/** Lets the textures go: when they are out of date, and when a world is joined. */
	public static void release() {
		if (source != null) for (UiTexture texture : MADE) source.release(texture);
		MADE.clear();
		hill = null;
	}
}
