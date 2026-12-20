package dev.snowballclient.client.gui.title;

import dev.snowballclient.client.gui.theme.Theme;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.LinearGradientPaint;
import java.awt.RadialGradientPaint;
import java.awt.geom.AffineTransform;
import java.awt.geom.Ellipse2D;
import java.util.Random;

/** Paints the main menu's scenery once at its exact size: the snowball, the hill, a snowflake, a shadow. */
public final class Scenery {
	private Scenery() {
	}

	private static Color color(int argb) {
		return new Color(argb, true);
	}

	/** A round snowball lit from the top left. Its marks are separate ({@link #marks}), so it can roll under a light that stays put. */
	public static void ball(Graphics2D g, int size, int accent) {
		float r = size / 2f - 0.5f;
		float c = size / 2f;
		int shade = Theme.lerpColor(accent, Theme.NIGHT, 0.25f);
		g.setPaint(new RadialGradientPaint(c - r * 0.35f, c - r * 0.4f, r * 1.5f, new float[]{0f, 0.45f, 1f},
				new Color[]{Color.WHITE, color(Theme.SNOW), color(shade)}));
		g.fill(new Ellipse2D.Float(c - r, c - r, r * 2, r * 2));
	}

	/** The dents that show the snowball turning. */
	public static void marks(Graphics2D g, int size, int accent) {
		float r = size / 2f - 0.5f;
		float c = size / 2f;
		g.setColor(color(Theme.withAlpha(Theme.lerpColor(accent, Theme.NIGHT, 0.35f), 0.55f)));
		float[][] dents = {{0.42f, 0.30f, 0.17f}, {-0.30f, 0.48f, 0.13f}, {0.10f, -0.55f, 0.15f}, {-0.55f, -0.18f, 0.12f}, {0.02f, 0.02f, 0.10f}};
		for (float[] d : dents) {
			float s = Math.max(1f, d[2] * r);
			g.fill(new Ellipse2D.Float(c + d[0] * r - s, c + d[1] * r - s, s * 2, s * 2));
		}
	}

	public static void flake(Graphics2D g, int size) {
		float r = size / 2f;
		g.setPaint(new RadialGradientPaint(r, r, r, new float[]{0f, 0.45f, 1f},
				new Color[]{Color.WHITE, new Color(255, 255, 255, 200), new Color(255, 255, 255, 0)}));
		g.fill(new Ellipse2D.Float(0, 0, size, size));
	}

	/** The soft shadow under the player's feet. */
	public static void shadow(Graphics2D g, int width, int height) {
		g.transform(AffineTransform.getScaleInstance(1, height / (double) width));
		float r = width / 2f;
		g.setPaint(new RadialGradientPaint(r, r, r, new float[]{0f, 1f}, new Color[]{color(Theme.withAlpha(Theme.NIGHT, 0.6f)), color(Theme.withAlpha(Theme.NIGHT, 0f))}));
		g.fill(new Ellipse2D.Float(0, 0, width, width));
	}

	/** Cold light in the air behind the player, so that dark clothes stand out from the night. */
	public static void halo(Graphics2D g, int width, int height, int accent) {
		g.transform(AffineTransform.getScaleInstance(1, height / (double) width));
		float r = width / 2f;
		int light = Theme.lerpColor(Theme.SNOW, accent, 0.55f);
		g.setPaint(new RadialGradientPaint(r, r, r, new float[]{0f, 0.35f, 0.7f, 1f}, new Color[]{color(Theme.withAlpha(light, 0.34f)),
				color(Theme.withAlpha(light, 0.22f)), color(Theme.withAlpha(light, 0.06f)), color(Theme.withAlpha(light, 0f))}));
		g.fill(new Ellipse2D.Float(0, 0, width, width));
	}

	/**
	 * The top of a snowball so big that the player stands on it, at night: bright where the light
	 * falls around the player, dark blue towards the edges of the screen, where text sits on it.
	 *
	 * @param centre where the player stands, in pixels from the left
	 * @param view   the width of the window in pixels, which the light is sized by
	 */
	public static void hill(Graphics2D g, int width, int height, float centre, float radius, float view, int accent) {
		Ellipse2D.Float hill = new Ellipse2D.Float(centre - radius, 0.5f, radius * 2, radius * 2);
		int dark = Theme.lerpColor(accent, Theme.NIGHT, 0.80f);
		int darker = Theme.lerpColor(accent, Theme.NIGHT, 0.93f);
		g.setPaint(new LinearGradientPaint(0, 0, 0, Math.max(1, height), new float[]{0f, 1f}, new Color[]{color(dark), color(darker)}));
		g.fill(hill);
		float light = view * 0.17f;
		AffineTransform before = g.getTransform();
		// The pool of light lies on the ground, so it is wider than it is deep.
		AffineTransform flat = new AffineTransform();
		flat.translate(centre, 0);
		flat.scale(1, 0.62);
		g.setPaint(new RadialGradientPaint(new java.awt.geom.Point2D.Float(0, 0), light, new java.awt.geom.Point2D.Float(0, 0), new float[]{0f, 0.35f, 1f},
				new Color[]{color(Theme.SNOW), color(Theme.withAlpha(Theme.lerpColor(Theme.SNOW, accent, 0.30f), 0.82f)), color(Theme.withAlpha(accent, 0f))},
				java.awt.MultipleGradientPaint.CycleMethod.NO_CYCLE, java.awt.MultipleGradientPaint.ColorSpaceType.SRGB, flat));
		g.fill(hill);
		g.setTransform(before);
		// A thin edge of light along the top.
		g.setPaint(new RadialGradientPaint(centre, 0, view * 0.42f, new float[]{0f, 1f}, new Color[]{new Color(255, 255, 255, 190), new Color(255, 255, 255, 0)}));
		g.setStroke(new BasicStroke(Math.max(1f, view / 960f)));
		g.draw(hill);
		// Glints in the snow.
		Random random = new Random(26);
		for (int i = 0; i < 60; i++) {
			float x = centre + (float) random.nextGaussian() * light * 0.6f;
			float y = random.nextFloat() * height;
			if (!hill.contains(x, y)) continue;
			float s = Math.max(1f, view / 1400f);
			g.setColor(new Color(255, 255, 255, 60 + random.nextInt(120)));
			g.fill(new Ellipse2D.Float(x, y, s, s));
		}
	}

	/** A 64 by 64 skin made of snow, with coal for eyes and a carrot: worn until the real one has loaded. */
	public static int[] snowSkin() {
		int[] argb = new int[64 * 64];
		Random random = new Random(7);
		for (int i = 0; i < argb.length; i++) {
			argb[i] = Theme.lerpColor(Theme.SNOW, 0xFFC9DDEE, random.nextFloat() * 0.6f) | 0xFF000000;
		}
		// The outer layer stays empty.
		clear(argb, 32, 0, 32, 16);
		clear(argb, 0, 32, 64, 16);
		clear(argb, 0, 48, 16, 16);
		clear(argb, 48, 48, 16, 16);
		int face = 8 * 64 + 8;
		argb[face + 3 * 64 + 2] = argb[face + 3 * 64 + 5] = 0xFF1B2733;
		argb[face + 5 * 64 + 3] = argb[face + 5 * 64 + 4] = 0xFFE8873A;
		for (int button = 0; button < 3; button++) argb[(22 + button * 3) * 64 + 23] = 0xFF1B2733;
		return argb;
	}

	private static void clear(int[] argb, int x, int y, int w, int h) {
		for (int row = y; row < y + h; row++) java.util.Arrays.fill(argb, row * 64 + x, row * 64 + x + w, 0);
	}
}
