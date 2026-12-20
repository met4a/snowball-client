package dev.snowballclient.client.hud;

/** Small drawing helpers built only from axis-aligned fills (no textures, no allocations). */
public final class GuiDraw {
	/** Anything that fills rectangles: a {@code Canvas}, or Minecraft's GUI graphics as {@code graphics::fill}. */
	@FunctionalInterface
	public interface Fill {
		void fill(int x1, int y1, int x2, int y2, int argb);
	}

	private GuiDraw() {
	}

	/** Rounded rectangle approximated with stepped corners; radius is clamped to half the size. */
	public static void roundedRect(Fill g, int x, int y, int w, int h, int radius, int argb) {
		if (w <= 0 || h <= 0 || (argb >>> 24) == 0) return;
		int r = Math.max(0, Math.min(radius, Math.min(w, h) / 2));
		if (r == 0) {
			g.fill(x, y, x + w, y + h, argb);
			return;
		}
		g.fill(x, y + r, x + w, y + h - r, argb);
		for (int i = 0; i < r; i++) {
			// Inset for row i of a quarter circle: r - sqrt(r^2 - (r - i - 0.5)^2)
			double dy = r - i - 0.5;
			int inset = (int) Math.round(r - Math.sqrt(Math.max(0, r * r - dy * dy)));
			g.fill(x + inset, y + i, x + w - inset, y + i + 1, argb);
			g.fill(x + inset, y + h - i - 1, x + w - inset, y + h - i, argb);
		}
	}

	/** A filled circle, drawn as one horizontal span per row. */
	public static void circle(Fill g, int centreX, int centreY, int radius, int argb) {
		if (radius <= 0 || (argb >>> 24) == 0) return;
		for (int dy = -radius; dy < radius; dy++) {
			double y = dy + 0.5;
			int half = (int) Math.round(Math.sqrt(Math.max(0, (double) radius * radius - y * y)));
			if (half <= 0) continue;
			g.fill(centreX - half, centreY + dy, centreX + half, centreY + dy + 1, argb);
		}
	}

	/**
	 * A filled circle with soft edges: each edge pixel is drawn as see-through as the share of it the
	 * circle covers (measured on four lines per row). The centre and radius may fall between pixels.
	 * Meant to be drawn in screen pixels, where {@link #circle}'s rows of whole GUI units show as steps.
	 */
	public static void smoothCircle(Fill g, double centreX, double centreY, double radius, int argb) {
		if (radius <= 0 || (argb >>> 24) == 0) return;
		final int samples = 4;
		double[] left = new double[samples];
		double[] right = new double[samples];
		int alpha = argb >>> 24;
		int rgb = argb & 0xFFFFFF;
		for (int y = (int) Math.floor(centreY - radius); y < (int) Math.ceil(centreY + radius); y++) {
			double minLeft = Double.MAX_VALUE, maxLeft = -Double.MAX_VALUE, minRight = Double.MAX_VALUE, maxRight = -Double.MAX_VALUE;
			for (int k = 0; k < samples; k++) {
				double dy = y + (k + 0.5) / samples - centreY;
				double half = Math.sqrt(Math.max(0, radius * radius - dy * dy));
				left[k] = centreX - half;
				right[k] = centreX + half;
				minLeft = Math.min(minLeft, left[k]);
				maxLeft = Math.max(maxLeft, left[k]);
				minRight = Math.min(minRight, right[k]);
				maxRight = Math.max(maxRight, right[k]);
			}
			if (maxRight <= minLeft) continue;
			// Pixels every line covers end to end are one solid span; the rest are partly covered.
			int solidFrom = (int) Math.ceil(maxLeft);
			int solidTo = (int) Math.floor(minRight);
			int from = (int) Math.floor(minLeft);
			int to = (int) Math.ceil(maxRight);
			if (solidTo > solidFrom) g.fill(solidFrom, y, solidTo, y + 1, argb);
			else solidFrom = solidTo = to;
			for (int x = from; x < to; x++) {
				if (x >= solidFrom && x < solidTo) {
					x = solidTo - 1;
					continue;
				}
				double covered = 0;
				for (int k = 0; k < samples; k++) covered += Math.max(0, Math.min(x + 1, right[k]) - Math.max(x, left[k]));
				int a = (int) Math.round(alpha * covered / samples);
				if (a > 0) g.fill(x, y, x + 1, y + 1, (a << 24) | rgb);
			}
		}
	}

	/** A soft halo: rings from {@code radius} inwards, each a little brighter, for glows behind logos. */
	public static void glow(Fill g, int centreX, int centreY, int radius, int argb, int steps) {
		float alpha = ((argb >>> 24) & 0xFF) / 255f;
		for (int i = steps; i >= 1; i--) {
			float t = i / (float) steps;
			circle(g, centreX, centreY, Math.round(radius * t), withAlpha(argb, alpha * (1f - t) * (1f - t) * 3f / steps));
		}
	}

	/** A vertical gradient drawn as horizontal bands; {@code bands} trades smoothness for fills. */
	public static void verticalGradient(Fill g, int x, int y, int w, int h, int topArgb, int bottomArgb, int bands) {
		if (w <= 0 || h <= 0) return;
		int count = Math.max(1, Math.min(bands, h));
		for (int i = 0; i < count; i++) {
			int y0 = y + (int) ((long) h * i / count);
			int y1 = i == count - 1 ? y + h : y + (int) ((long) h * (i + 1) / count);
			if (y1 <= y0) continue;
			g.fill(x, y0, x + w, y1, lerp(topArgb, bottomArgb, (i + 0.5f) / count));
		}
	}

	/** A horizontal gradient drawn as vertical bands; {@code bands} trades smoothness for fills. */
	public static void horizontalGradient(Fill g, int x, int y, int w, int h, int leftArgb, int rightArgb, int bands) {
		if (w <= 0 || h <= 0) return;
		int count = Math.max(1, Math.min(bands, w));
		for (int i = 0; i < count; i++) {
			int x0 = x + (int) ((long) w * i / count);
			int x1 = i == count - 1 ? x + w : x + (int) ((long) w * (i + 1) / count);
			if (x1 <= x0) continue;
			g.fill(x0, y, x1, y + h, lerp(leftArgb, rightArgb, (i + 0.5f) / count));
		}
	}

	/** How far row {@code i} of a rounded corner of radius {@code r} is indented (row 0 is the outermost). */
	public static int cornerInset(int r, int i) {
		if (i < 0 || i >= r) return 0;
		double dy = r - i - 0.5;
		return (int) Math.round(r - Math.sqrt(Math.max(0, r * r - dy * dy)));
	}

	/** Same colour mixing as the theme uses, kept here so drawing helpers do not depend on it. */
	private static int lerp(int from, int to, float t) {
		float k = Math.max(0f, Math.min(1f, t));
		int out = 0;
		for (int shift = 0; shift < 32; shift += 8) {
			int a = (from >>> shift) & 0xFF;
			int b = (to >>> shift) & 0xFF;
			out |= Math.round(a + (b - a) * k) << shift;
		}
		return out;
	}

	private static int withAlpha(int argb, float alpha) {
		int a = Math.round(Math.max(0f, Math.min(1f, alpha)) * 255f);
		return (a << 24) | (argb & 0xFFFFFF);
	}

	/** One-pixel outline with stepped corners matching {@link #roundedRect}. */
	public static void roundedOutline(Fill g, int x, int y, int w, int h, int radius, int argb) {
		if (w <= 1 || h <= 1 || (argb >>> 24) == 0) return;
		int r = Math.max(0, Math.min(radius, Math.min(w, h) / 2));
		// The top and bottom lines run on from where the corners' first row ends, so there is no gap between them.
		int edge = r > 0 ? cornerInset(r, 0) + 1 : 0;
		g.fill(x + edge, y, x + w - edge, y + 1, argb);
		g.fill(x + edge, y + h - 1, x + w - edge, y + h, argb);
		g.fill(x, y + r, x + 1, y + h - r, argb);
		g.fill(x + w - 1, y + r, x + w, y + h - r, argb);
		for (int i = 0; i < r; i++) {
			double dy = r - i - 0.5;
			int inset = (int) Math.round(r - Math.sqrt(Math.max(0, r * r - dy * dy)));
			int next = i + 1 < r ? (int) Math.round(r - Math.sqrt(Math.max(0, r * r - (dy - 1) * (dy - 1)))) : 0;
			int len = Math.max(1, inset - next);
			g.fill(x + inset - len + 1, y + i, x + inset + 1, y + i + 1, argb);
			g.fill(x + w - inset - 1, y + i, x + w - inset + len - 1, y + i + 1, argb);
			g.fill(x + inset - len + 1, y + h - i - 1, x + inset + 1, y + h - i, argb);
			g.fill(x + w - inset - 1, y + h - i - 1, x + w - inset + len - 1, y + h - i, argb);
		}
	}
}
