package dev.snowballclient.client.hud;

import dev.snowballclient.client.gui.theme.Theme;
import dev.snowballclient.client.module.Module;
import dev.snowballclient.client.module.ModuleCategory;
import dev.snowballclient.client.module.ModuleRegistry;
import dev.snowballclient.client.platform.GuiCanvas;
import dev.snowballclient.client.module.setting.BooleanSetting;
import dev.snowballclient.client.module.setting.NumberSetting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;

/**
 * A module that draws a movable HUD element. Position is stored as a fraction of the free screen
 * space inside a small margin, so the element stays fully visible at every resolution and GUI scale.
 */
public abstract class HudModule extends Module {
	/** Draws backgrounds as glass; HUD elements are drawn one at a time on the render thread, so one is shared. */
	private static final GuiCanvas CANVAS = new GuiCanvas();
	/** The margin kept from the screen's edges, in GUI units, so an element in a corner is not cut by it. */
	public static final int INSET = 2;

	public final NumberSetting posX;
	public final NumberSetting posY;
	public final NumberSetting scale;
	public final NumberSetting rotation;
	public final BooleanSetting locked;
	public final BooleanSetting background;
	public final NumberSetting backgroundOpacity;

	protected HudModule(String id, String name, String description, ModuleCategory category, double defaultX, double defaultY) {
		this(id, name, description, category, defaultX, defaultY, true);
	}

	protected HudModule(String id, String name, String description, ModuleCategory category, double defaultX, double defaultY, boolean defaultBackground) {
		super(id, name, description, category);
		posX = setting(new NumberSetting("x", "Position X", "Horizontal position", defaultX, 0, 1, 0.005));
		posY = setting(new NumberSetting("y", "Position Y", "Vertical position", defaultY, 0, 1, 0.005));
		scale = setting(new NumberSetting("scale", "Scale", "Element size", 1.0, 0.5, 3.0, 0.05));
		rotation = setting(new NumberSetting("rotation", "Rotation", "Turn the element, in degrees", 0, -180, 180, 5));
		locked = setting(new BooleanSetting("locked", "Lock position", "Keep the HUD editor from moving this one", false));
		background = setting(new BooleanSetting("background", "Background", "Draw a translucent panel behind the element", defaultBackground));
		backgroundOpacity = setting(new NumberSetting("background_opacity", "Background opacity", "", 0.45, 0.05, 1, 0.05));
	}

	private int lastX;
	private int lastY;
	private int lastWidth;
	private int lastHeight;
	/** The content's own size, scale and turn when last drawn; 0 width while it is hidden. */
	private int drawnWidth;
	private int drawnHeight;
	private float drawnScale = 1f;
	private float drawnAngle;

	/**
	 * A point on the screen, in GUI units, in this element's own units (before its scale and turn), or
	 * null when it is not on screen. For elements with something to click while the mouse is free.
	 */
	public final double[] localPoint(double guiX, double guiY) {
		if (drawnWidth <= 0 || drawnHeight <= 0) return null;
		double cx = lastX + drawnWidth * drawnScale / 2.0;
		double cy = lastY + drawnHeight * drawnScale / 2.0;
		double dx = guiX - cx;
		double dy = guiY - cy;
		double cos = Math.cos(-drawnAngle);
		double sin = Math.sin(-drawnAngle);
		double rx = dx * cos - dy * sin;
		double ry = dx * sin + dy * cos;
		return new double[]{rx / drawnScale + drawnWidth / 2.0, ry / drawnScale + drawnHeight / 2.0};
	}

	/**
	 * Where this element was last drawn, in GUI units: x, y, width, height, already scaled. The HUD
	 * editor uses it to draw a box you can grab; it is empty until the element has been on screen.
	 */
	public final int[] lastBounds() {
		return new int[]{lastX, lastY, lastWidth, lastHeight};
	}

	/** Moves the element so its top left corner lands here, as far as the screen (less its margin) allows. */
	public final void moveTo(double x, double y, int guiWidth, int guiHeight) {
		double freeX = Math.max(1, guiWidth - lastWidth - 2 * INSET);
		double freeY = Math.max(1, guiHeight - lastHeight - 2 * INSET);
		posX.set(Math.max(0, Math.min(1, (x - INSET) / freeX)));
		posY.set(Math.max(0, Math.min(1, (y - INSET) / freeY)));
	}

	/** Content size in unscaled GUI pixels; return 0 width to hide this frame. */
	protected abstract int contentWidth(Minecraft mc);

	protected abstract int contentHeight(Minecraft mc);

	protected abstract void renderContent(GuiGraphicsExtractor g, Minecraft mc, Theme theme, int width, int height);

	public final void render(GuiGraphicsExtractor g, Minecraft mc, Theme theme) {
		int w = contentWidth(mc);
		int h = contentHeight(mc);
		if (w <= 0 || h <= 0) {
			drawnWidth = 0;
			return;
		}
		float s = scale.floatValue();
		float x = INSET + (float) (posX.get() * Math.max(0, g.guiWidth() - w * s - 2 * INSET));
		float y = INSET + (float) (posY.get() * Math.max(0, g.guiHeight() - h * s - 2 * INSET));
		lastX = Math.round(x);
		lastY = Math.round(y);
		lastWidth = Math.round(w * s);
		lastHeight = Math.round(h * s);
		float angle = (float) Math.toRadians(rotation.get());
		drawnWidth = w;
		drawnHeight = h;
		drawnScale = s;
		drawnAngle = angle;
		g.pose().pushMatrix();
		// Turning happens around the middle of the element, so it stays where it was put.
		g.pose().translate(Math.round(x) + w * s / 2f, Math.round(y) + h * s / 2f);
		if (angle != 0f) g.pose().rotate(angle);
		g.pose().scale(s, s);
		g.pose().translate(-w / 2f, -h / 2f);
		if (background.isOn()) {
			dev.snowballclient.client.gui.Glass.hud(CANVAS.wrap(g), theme, w, h, backgroundOpacity.floatValue(), glassQuality(theme));
		}
		renderContent(g, mc, theme, w, h);
		g.pose().popMatrix();
	}

	/**
	 * A pane of HUD glass in the element's own units, for elements made of several, such as the keys of
	 * the keystrokes. False where glass cannot be drawn, for the element to draw its own fill instead.
	 */
	protected final boolean glassPane(GuiGraphicsExtractor g, Theme theme, int x, int y, int w, int h, int radius, float opacity) {
		return dev.snowballclient.client.gui.Glass.hudPane(CANVAS.wrap(g), theme, x, y, w, h, radius, opacity, glassQuality(theme));
	}

	private static String glassQuality(Theme theme) {
		boolean fpsBoost = ModuleRegistry.FPS_BOOST != null && ModuleRegistry.FPS_BOOST.isEnabled();
		return theme.hudGlassQuality(fpsBoost);
	}
}
