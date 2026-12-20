package dev.snowballclient.client.gui.title;

/**
 * The snow falling on the main menu. Where a flake is depends only on the time and the wind, so
 * nothing is created while it snows. Spinning the player stirs the air, like shaking a snow globe.
 */
public final class Snowfall {
	/** Draws one flake: {@code size} is 0, 1 or 2, {@code alpha} 0 to 1. */
	@FunctionalInterface
	public interface Pen {
		void flake(float x, float y, int size, float alpha);
	}

	public static final int FLAKES = 72;
	/** Flakes nearer than this are in front of the player. */
	private static final float NEAR = 0.62f;
	private static final float FALL = 13f;

	private final float[] column = new float[FLAKES];
	private final float[] row = new float[FLAKES];
	private final float[] depth = new float[FLAKES];
	private final float[] phase = new float[FLAKES];
	private float time;
	/** How far the wind has carried the nearest flakes, and how fast it blows now, in GUI units. */
	private float drift;
	private float wind;

	public Snowfall(long seed) {
		java.util.Random random = new java.util.Random(seed);
		for (int i = 0; i < FLAKES; i++) {
			column[i] = random.nextFloat();
			row[i] = random.nextFloat();
			depth[i] = 0.3f + 0.7f * random.nextFloat();
			phase[i] = random.nextFloat() * (float) (Math.PI * 2);
		}
	}

	/** @param spin how fast the player is being turned, in degrees a second */
	public void update(float seconds, float spin) {
		float dt = Math.max(0f, Math.min(seconds, 0.25f));
		time += dt;
		float blown = Math.max(-160f, Math.min(160f, spin * 0.22f));
		wind += (4f + blown - wind) * (1f - (float) Math.exp(-2.2f * dt));
		drift += wind * dt;
	}

	/** Draws the flakes behind the player, or the ones in front. */
	public void draw(boolean front, int width, int height, Pen pen) {
		for (int i = 0; i < FLAKES; i++) {
			float d = depth[i];
			if (d >= NEAR != front) continue;
			float sway = (float) Math.sin(time * (0.5f + d * 0.6f) + phase[i]) * 5f * d;
			float x = wrap(column[i] * width + drift * d + sway, width);
			float y = wrap(row[i] * height + time * FALL * (0.5f + d), height);
			// They thin out towards the ground rather than vanishing at the edge.
			float fade = Math.min(1f, Math.min(y / 14f, (height - y) / 40f));
			pen.flake(x, y, d > 0.86f ? 2 : d > 0.5f ? 1 : 0, (0.25f + 0.6f * d) * Math.max(0f, fade));
		}
	}

	private static float wrap(float v, int size) {
		float r = v % size;
		return r < 0 ? r + size : r;
	}
}
