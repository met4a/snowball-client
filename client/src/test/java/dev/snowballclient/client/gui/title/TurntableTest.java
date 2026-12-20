package dev.snowballclient.client.gui.title;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class TurntableTest {
	/** Drags steadily to the right for half a second, lets go, and lets the player spin for three. */
	private static Turntable thrown(int fps) {
		Turntable table = new Turntable();
		float dt = 1f / fps;
		table.grab();
		for (int i = 0; i < fps / 2; i++) {
			table.drag(120.0 * dt, 0);
			table.update(dt, true);
		}
		table.letGo();
		for (int i = 0; i < fps * 3; i++) table.update(dt, true);
		return table;
	}

	@Test
	void aThrowSpinsOnAndEndsInTheSamePlaceAtEveryFrameRate() {
		float held = Turntable.REST_YAW + 60f * 0.9f;
		float at60 = thrown(60).yaw();
		assertTrue(at60 > held + 10f, "it keeps turning after it is let go");
		assertEquals(at60, thrown(30).yaw(), 4f);
		assertEquals(at60, thrown(240).yaw(), 4f);
	}

	@Test
	void spinningSlowsToAStop() {
		Turntable table = thrown(60);
		for (int i = 0; i < 600; i++) table.update(1f / 60, true);
		assertEquals(0f, table.spin());
		float yaw = table.yaw();
		table.update(1f, true);
		assertEquals(yaw, table.yaw());
	}

	@Test
	void tiltAndZoomStayWithinTheirLimits() {
		Turntable table = new Turntable();
		table.grab();
		table.drag(0, 10_000);
		table.zoomBy(500);
		for (int i = 0; i < 200; i++) {
			table.update(1f / 60, true);
			// The springs may pass their target by a hair on the way.
			assertTrue(table.pitch() <= Turntable.MAX_PITCH + 2f && table.zoom() <= Turntable.MAX_ZOOM + 0.1f);
		}
		assertEquals(Turntable.MAX_PITCH, table.pitch(), 0.01f);
		assertEquals(Turntable.MAX_ZOOM, table.zoom(), 0.01f);
		table.drag(0, -20_000);
		table.zoomBy(-500);
		for (int i = 0; i < 200; i++) table.update(1f / 60, true);
		assertEquals(Turntable.MIN_PITCH, table.pitch(), 0.01f);
		assertEquals(Turntable.MIN_ZOOM, table.zoom(), 0.01f);
	}

	@Test
	void resetGoesBackTheShortWayRound() {
		Turntable table = thrown(60);
		float before = table.yaw();
		table.zoomBy(3);
		table.reset();
		float travelled = 0f;
		float last = before;
		for (int i = 0; i < 300; i++) {
			table.update(1f / 60, true);
			travelled += Math.abs(table.yaw() - last);
			last = table.yaw();
		}
		assertEquals(0f, Math.IEEEremainder(table.yaw() - Turntable.REST_YAW, 360), 0.1);
		assertTrue(travelled <= 181f, "never more than half a turn");
		assertEquals(1f, table.zoom(), 0.01f);
		assertEquals(0f, table.pitch(), 0.01f);
	}

	@Test
	void withReducedMotionItFollowsTheHandAndStopsWithIt() {
		Turntable table = new Turntable();
		table.grab();
		table.drag(50, 0);
		table.update(1f / 60, false);
		assertEquals(Turntable.REST_YAW + 45f, table.yaw(), 0.01f);
		table.letGo();
		table.update(1f / 60, false);
		assertEquals(Turntable.REST_YAW + 45f, table.yaw(), 0.01f);
		table.reset();
		table.update(1f / 60, false);
		assertEquals(Turntable.REST_YAW, table.yaw(), 0.01f);
	}

	@Test
	void keysTurnItInSteps() {
		Turntable table = new Turntable();
		table.turn(30f);
		table.turn(30f);
		for (int i = 0; i < 300; i++) table.update(1f / 60, true);
		assertEquals(Turntable.REST_YAW + 60f, table.yaw(), 0.1f);
	}
}
