package dev.snowballclient.client.gui.title;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class TitleSceneTest {
	@Test
	void snowStaysInTheWindowAndIsNeverDrawnTwice() {
		Snowfall snow = new Snowfall(1);
		for (int i = 0; i < 400; i++) {
			snow.update(1f / 20, i % 100 < 10 ? 700f : 0f);
			int[] drawn = new int[1];
			Snowfall.Pen pen = (x, y, size, alpha) -> {
				drawn[0]++;
				assertTrue(x >= 0 && x <= 480 && y >= 0 && y <= 270, x + ", " + y);
				assertTrue(size >= 0 && size <= 2);
				assertTrue(alpha >= 0f && alpha <= 1f);
			};
			snow.draw(false, 480, 270, pen);
			int behind = drawn[0];
			snow.draw(true, 480, 270, pen);
			assertEquals(Snowfall.FLAKES, drawn[0]);
			assertTrue(behind > 0 && behind < Snowfall.FLAKES, "some behind the player, some in front");
		}
	}

	@Test
	void theStandInSkinIsWholeUnderneathAndEmptyOnTop() {
		int[] skin = Scenery.snowSkin();
		assertEquals(64 * 64, skin.length);
		assertEquals(0xFF, skin[8 * 64 + 8] >>> 24, "the face");
		assertEquals(0xFF, skin[20 * 64 + 20] >>> 24, "the body");
		assertEquals(0, skin[8 * 64 + 40] >>> 24, "the hat");
		assertEquals(0, skin[36 * 64 + 20] >>> 24, "the jacket");
	}

	@Test
	void theHillIsBrightWhereThePlayerStandsAndDarkUnderTheText() {
		int width = 1130;
		BufferedImage image = new BufferedImage(width, 250, BufferedImage.TYPE_INT_ARGB);
		java.awt.Graphics2D g = image.createGraphics();
		Scenery.hill(g, width, 250, 565, 1920, 960, 0xFF7FCBFF);
		g.dispose();
		assertTrue(brightness(image.getRGB(565, 12)) > 200);
		assertTrue(brightness(image.getRGB(170, 200)) < 50);
		assertEquals(0, image.getRGB(2, 2) >>> 24, "the sky over its edge shows through");
	}

	private static int brightness(int argb) {
		return (argb >> 8) & 0xFF;
	}

	@Test
	void serversAreKeptNewestFirstAcrossRuns(@TempDir Path dir) {
		Path file = dir.resolve("recent-servers.json");
		RecentServers servers = new RecentServers(file);
		servers.load();
		assertTrue(servers.list().isEmpty());
		servers.joined("One", "one.example");
		servers.joined("Two", "two.example:25566");
		servers.joined("One again", "ONE.example");
		servers.joined("", " ");
		for (int i = 0; i < 2; i++) {
			assertEquals(List.of(new RecentServers.Server("One again", "ONE.example"), new RecentServers.Server("Two", "two.example:25566")), servers.list());
			servers = new RecentServers(file);
			servers.load();
		}
		for (int i = 0; i < 10; i++) servers.joined("S" + i, i + ".example");
		assertEquals(RecentServers.MAX, servers.list().size());
		assertEquals("9.example", servers.list().get(0).address());
	}

	@Test
	void aDamagedServerListIsLeftOut(@TempDir Path dir) throws IOException {
		Path file = dir.resolve("recent-servers.json");
		Files.writeString(file, "{\"schemaVersion\":1,\"servers\":[7,{\"name\":\"No address\"},{\"name\":5,\"address\":\"ok.example\"}]}");
		RecentServers servers = new RecentServers(file);
		servers.load();
		assertEquals(List.of(new RecentServers.Server("", "ok.example")), servers.list());
		Files.writeString(file, "not json");
		servers.load();
		assertTrue(servers.list().isEmpty());
	}
}
