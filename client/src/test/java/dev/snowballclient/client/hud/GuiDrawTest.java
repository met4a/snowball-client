package dev.snowballclient.client.hud;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class GuiDrawTest {
	/** Adds up what each fill puts on a grid, as opacity from 0 to 1 per pixel. */
	static final class Grid implements GuiDraw.Fill {
		final double[][] cover;
		final int offset;
		int fills;

		Grid(int size) {
			cover = new double[size][size];
			offset = size / 2;
		}

		@Override
		public void fill(int x1, int y1, int x2, int y2, int argb) {
			fills++;
			double a = (argb >>> 24) / 255.0;
			for (int y = y1; y < y2; y++) {
				for (int x = x1; x < x2; x++) cover[y + offset][x + offset] += a;
			}
		}

		double total() {
			double sum = 0;
			for (double[] row : cover) for (double v : row) sum += v;
			return sum;
		}
	}

	@Test
	void smoothCircleCoversTheCirclesArea() {
		for (double r : new double[]{3, 10.5, 40, 102}) {
			Grid grid = new Grid(260);
			GuiDraw.smoothCircle(grid, 0.25, -0.5, r, 0xFFFFFFFF);
			double area = Math.PI * r * r;
			// Opacity rounds to 1/255 per edge pixel, so allow a little either way.
			assertEquals(area, grid.total(), area * 0.01 + 2, "radius " + r);
		}
	}

	@Test
	void smoothCircleEdgesAreSoftAndNothingOverlaps() {
		Grid grid = new Grid(120);
		GuiDraw.smoothCircle(grid, 0, 0, 30, 0xFFFFFFFF);
		boolean soft = false;
		for (double[] row : grid.cover) {
			for (double v : row) {
				assertTrue(v <= 1.0 + 1e-9, "a pixel was drawn twice");
				if (v > 0.05 && v < 0.95) soft = true;
			}
		}
		assertTrue(soft, "the edge has part-covered pixels");
		assertEquals(1.0, grid.cover[60][60], 1e-9, "the middle is solid");
		assertEquals(0.0, grid.cover[60 - 31][60], 1e-9, "nothing above the top");
	}

	@Test
	void smoothCircleKeepsTheColourAndScalesItsOpacity() {
		int[] seen = new int[1];
		GuiDraw.smoothCircle((x1, y1, x2, y2, argb) -> {
			assertEquals(0x123456, argb & 0xFFFFFF);
			assertTrue((argb >>> 24) <= 0x80);
			seen[0]++;
		}, 0, 0, 5, 0x80123456);
		assertTrue(seen[0] > 0);
		GuiDraw.smoothCircle((x1, y1, x2, y2, argb) -> fail("drew a circle with no radius"), 0, 0, 0, 0xFFFFFFFF);
	}
}
