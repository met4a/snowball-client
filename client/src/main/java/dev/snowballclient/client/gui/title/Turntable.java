package dev.snowballclient.client.gui.title;

import dev.snowballclient.client.gui.anim.Spring;

/**
 * How the player on the main menu is turned, tilted and zoomed. A drag is followed closely but not
 * rigidly, keeps its spin when let go and slows to a stop; tilt and zoom are springs held within
 * limits. Everything moves by elapsed time, so it feels the same at every frame rate.
 */
public final class Turntable {
	/** A little to the side, the way the player stands when nobody has touched it. */
	static final float REST_YAW = -22f;
	static final float MIN_PITCH = -12f;
	static final float MAX_PITCH = 32f;
	static final float MIN_ZOOM = 0.85f;
	static final float MAX_ZOOM = 1.9f;
	/** Degrees per GUI unit dragged. */
	private static final float TURN = 0.9f;
	private static final float TILT = 0.35f;
	private static final float ZOOM_STEP = 0.12f;
	/** How quickly a held player catches up with the mouse, and a spinning one slows down, per second. */
	private static final float FOLLOW = 28f;
	private static final float FRICTION = 2.6f;
	private static final float HOME = 7f;
	private static final float MAX_SPIN = 900f;

	private final Spring pitch = Spring.standard(0f);
	private final Spring zoom = Spring.standard(1f);
	private float yaw = REST_YAW;
	private float wantedYaw = REST_YAW;
	private float spin;
	private boolean held;
	private boolean returning;

	public void grab() {
		held = true;
		returning = false;
		wantedYaw = yaw;
	}

	public void drag(double dx, double dy) {
		if (!held) return;
		wantedYaw += (float) dx * TURN;
		tilt((float) dy * TILT);
	}

	public void letGo() {
		// A flick over before a frame was drawn has no speed to spin on with: it still ends where it was dragged to.
		if (held && spin == 0f) returning = true;
		held = false;
	}

	public boolean held() {
		return held;
	}

	/** Turns by a fixed amount, for the keyboard. */
	public void turn(float degrees) {
		wantedYaw = (returning ? wantedYaw : yaw) + degrees;
		returning = true;
		spin = 0f;
	}

	private void tilt(float degrees) {
		pitch.setTarget(clamp(pitch.target() + degrees, MIN_PITCH, MAX_PITCH));
	}

	public void zoomBy(double steps) {
		zoom.setTarget(clamp(zoom.target() + (float) steps * ZOOM_STEP, MIN_ZOOM, MAX_ZOOM));
	}

	/** Back to how it started, the short way round. */
	public void reset() {
		held = false;
		returning = true;
		spin = 0f;
		wantedYaw = REST_YAW + 360f * Math.round((yaw - REST_YAW) / 360f);
		pitch.setTarget(0f);
		zoom.setTarget(1f);
	}

	/** @param motion false while Reduce Motion is on: everything goes straight to where it should be */
	public void update(float seconds, boolean motion) {
		if (!motion) {
			if (held || returning) yaw = wantedYaw;
			returning = false;
			spin = 0f;
			pitch.snap(pitch.target());
			zoom.snap(zoom.target());
			return;
		}
		float dt = Math.max(0f, Math.min(seconds, 0.25f));
		pitch.update(dt);
		zoom.update(dt);
		if (dt == 0f) return;
		if (held) {
			float step = (wantedYaw - yaw) * share(FOLLOW, dt);
			yaw += step;
			spin += (clamp(step / dt, -MAX_SPIN, MAX_SPIN) - spin) * share(20f, dt);
		} else if (returning) {
			yaw += (wantedYaw - yaw) * share(HOME, dt);
			if (Math.abs(wantedYaw - yaw) < 0.05f) {
				yaw = wantedYaw;
				returning = false;
			}
		} else if (spin != 0f) {
			// The exact distance covered while slowing down, whatever the frame rate.
			float slowed = spin * (float) Math.exp(-FRICTION * dt);
			yaw += (spin - slowed) / FRICTION;
			spin = Math.abs(slowed) < 0.5f ? 0f : slowed;
		}
	}

	private static float share(float rate, float dt) {
		return 1f - (float) Math.exp(-rate * dt);
	}

	private static float clamp(float v, float min, float max) {
		return Math.max(min, Math.min(max, v));
	}

	public float yaw() {
		return yaw;
	}

	public float pitch() {
		return pitch.get();
	}

	public float zoom() {
		return zoom.get();
	}

	/** Degrees a second, signed; what the cape and the snow react to. */
	public float spin() {
		return spin;
	}
}
