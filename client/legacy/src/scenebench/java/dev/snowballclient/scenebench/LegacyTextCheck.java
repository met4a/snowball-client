package dev.snowballclient.scenebench;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.mojang.blaze3d.platform.GlStateManager;
import dev.snowballclient.client.perf.Optimizations;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gl.Framebuffer;
import org.lwjgl.BufferUtils;
import org.lwjgl.opengl.GL11;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.ByteBuffer;
import java.nio.file.Files;
import java.nio.file.Path;

/**
 * Draws lines of text that test what the game carries from one text layer or wrapped line to the next, first
 * from Snowball's recorded lines and then by the game itself, and counts the pixels that differ. Only touches
 * Snowball's classes when called, so the harness still loads on a game without Snowball.
 */
final class LegacyTextCheck {
	private static final int WIDTH = 512;
	private static final int BAND = 32;
	private static final int WRAP_WIDTH = 150;
	/** More draws than Snowball waits for before recording a line. */
	static final int WARM_FRAMES = 16;

	/** A line and how it is drawn: with its shadow, as a wrapped paragraph or plainly. */
	private record Case(String text, int color, String how) {
	}

	private static final Case[] CASES = {
			new Case("Kills: \u00a7a\u00a7l5", 0xFFFFFF, "shadow"),
			new Case("\u00a7lBold then \u00a7rplain after", 0xFFFFFF, "shadow"),
			new Case("\u00a7oItalic tail \u00a7l\u00a7obold italic", 0xFFFFFF, "shadow"),
			new Case("\u0130stanbul \u00a7aGreen \u00a7bAqua \u00a7lend", 0xFFFFFF, "shadow"),
			new Case("\u00a7cRed \u00a7lbold \u00a7r\u00a79blue", 0xFFFFFF, "shadow"),
			new Case("Base colour \u00a7rafter reset", 0xFF55AAFF, "shadow"),
			new Case("Plain white text 0123", 0xFFFFFF, "plain"),
			new Case("\u00a7lBold to the end", 0xFFFFFF, "plain"),
			new Case("\u00a7aGreen words that wrap onto another line \u00a7rreset and then more words here", 0xFFFFFF, "wrapped"),
			new Case("\u00a7lBold words that wrap onto a second line of text \u00a7oand italic", 0xFFFFFF, "wrapped"),
			new Case("Plain words \u00a7cthen red words that run past the edge \u00a7r and back", 0xFFFFFF, "wrapped"),
	};

	private LegacyTextCheck() {
	}

	/** Whether there is anything to compare: Snowball is installed and its text change is on. */
	static boolean applies() {
		return Optimizations.TEXT_LAYOUT.on();
	}

	/** One frame's worth of drawing with Snowball's change on, so that it records every line. */
	static void warm() {
		Framebuffer target = new Framebuffer(WIDTH, BAND * CASES.length, false);
		drawAll(target, new int[CASES.length]);
		target.delete();
	}

	/** Draws everything both ways and writes what differs into {@code into}; pictures go to {@code out}. */
	static void compare(JsonObject into, Path out) {
		int height = BAND * CASES.length;
		Framebuffer target = new Framebuffer(WIDTH, height, false);
		int[] widthsOn = new int[CASES.length];
		int[] on = drawAll(target, widthsOn);
		Optimizations.TEXT_LAYOUT.setWanted(false);
		int[] widthsOff = new int[CASES.length];
		int[] off;
		try {
			off = drawAll(target, widthsOff);
		} finally {
			Optimizations.TEXT_LAYOUT.setWanted(true);
		}
		target.delete();
		JsonArray cases = new JsonArray();
		int total = 0;
		for (int i = 0; i < CASES.length; i++) {
			int differing = 0;
			for (int y = i * BAND; y < (i + 1) * BAND; y++) {
				for (int x = 0; x < WIDTH; x++) {
					if (on[y * WIDTH + x] != off[y * WIDTH + x]) differing++;
				}
			}
			total += differing;
			JsonObject entry = new JsonObject();
			entry.addProperty("text", CASES[i].text().replace('\u00a7', '&'));
			entry.addProperty("how", CASES[i].how());
			entry.addProperty("differing_pixels", differing);
			entry.addProperty("width_snowball", widthsOn[i]);
			entry.addProperty("width_game", widthsOff[i]);
			cases.add(entry);
		}
		into.add("cases", cases);
		into.addProperty("differing_pixels", total);
		try {
			Files.createDirectories(out);
			ImageIO.write(image(on, height), "png", out.resolve("textcheck_snowball.png").toFile());
			ImageIO.write(image(off, height), "png", out.resolve("textcheck_game.png").toFile());
		} catch (IOException e) {
			throw new UncheckedIOException(e);
		}
	}

	/** @return the picture, top row first, as ARGB */
	private static int[] drawAll(Framebuffer target, int[] widths) {
		MinecraftClient client = MinecraftClient.getInstance();
		TextRenderer font = client.textRenderer;
		int height = target.viewportHeight;
		target.bind(true);
		GlStateManager.clearColor(0, 0, 0, 1);
		GlStateManager.clear(GL11.GL_COLOR_BUFFER_BIT);
		GlStateManager.matrixMode(GL11.GL_PROJECTION);
		GlStateManager.pushMatrix();
		GlStateManager.loadIdentity();
		GlStateManager.ortho(0, WIDTH, height, 0, 1000, 3000);
		GlStateManager.matrixMode(GL11.GL_MODELVIEW);
		GlStateManager.pushMatrix();
		GlStateManager.loadIdentity();
		GlStateManager.translate(0F, 0F, -2000F);
		GlStateManager.disableLighting();
		GlStateManager.disableDepthTest();
		GlStateManager.enableTexture();
		GlStateManager.enableBlend();
		GlStateManager.blendFuncSeparate(770, 771, 1, 0);
		GlStateManager.color(1, 1, 1, 1);
		for (int i = 0; i < CASES.length; i++) {
			Case c = CASES[i];
			int y = i * BAND + 4;
			switch (c.how()) {
				case "shadow" -> widths[i] = font.draw(c.text(), 4F, y, c.color(), true);
				case "plain" -> widths[i] = font.draw(c.text(), 4F, y, c.color(), false);
				default -> {
					font.drawTrimmed(c.text(), 4, y, WRAP_WIDTH, c.color());
					widths[i] = font.getHeightSplit(c.text(), WRAP_WIDTH);
				}
			}
		}
		ByteBuffer pixels = BufferUtils.createByteBuffer(WIDTH * height * 4);
		GL11.glReadPixels(0, 0, WIDTH, height, GL11.GL_RGBA, GL11.GL_UNSIGNED_BYTE, pixels);
		GlStateManager.matrixMode(GL11.GL_PROJECTION);
		GlStateManager.popMatrix();
		GlStateManager.matrixMode(GL11.GL_MODELVIEW);
		GlStateManager.popMatrix();
		GlStateManager.enableDepthTest();
		target.unbind();
		GlStateManager.viewport(0, 0, client.width, client.height);
		int[] argb = new int[WIDTH * height];
		for (int y = 0; y < height; y++) {
			for (int x = 0; x < WIDTH; x++) {
				int at = ((height - 1 - y) * WIDTH + x) * 4;
				argb[y * WIDTH + x] = 0xFF000000 | (pixels.get(at) & 0xFF) << 16 | (pixels.get(at + 1) & 0xFF) << 8 | pixels.get(at + 2) & 0xFF;
			}
		}
		return argb;
	}

	private static BufferedImage image(int[] argb, int height) {
		BufferedImage picture = new BufferedImage(WIDTH, height, BufferedImage.TYPE_INT_ARGB);
		picture.setRGB(0, 0, WIDTH, height, argb, 0, WIDTH);
		return picture;
	}
}
