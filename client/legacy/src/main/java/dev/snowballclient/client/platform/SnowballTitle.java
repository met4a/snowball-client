package dev.snowballclient.client.platform;

import dev.snowballclient.client.SnowballClient;
import dev.snowballclient.client.gui.TitleMenuView;
import dev.snowballclient.client.module.ModuleRegistry;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.screen.TitleScreen;
import org.lwjgl.opengl.Display;

/**
 * Shows Snowball's main menu wherever Minecraft would show its title screen. The swap happens in
 * setScreen (see MinecraftClientMixin), so returning to the title from any other screen lands here too.
 */
public final class SnowballTitle {
	private SnowballTitle() {
	}

	public static Screen replace(Screen screen) {
		if (!(screen instanceof TitleScreen) || MinecraftClient.getInstance().isDemo()) return screen;
		SnowballClient client = SnowballClient.get();
		if (client == null || ModuleRegistry.INTERFACE == null || !ModuleRegistry.INTERFACE.customMainMenu.isOn()) return screen;
		return new LegacyScreen(new TitleMenuView(client, new LegacyTitleActions()), null);
	}

	/**
	 * Minecraft 1.8.9 draws menus outside a world 30 times a second. With the player turning under the
	 * mouse, Snowball's goes up to what the monitor shows, and never past the player's own limit.
	 */
	public static int frameLimit(int limit) {
		MinecraftClient mc = MinecraftClient.getInstance();
		if (mc.world != null || !(mc.currentScreen instanceof LegacyScreen screen && screen.view() instanceof TitleMenuView)) return limit;
		return Math.max(limit, Math.min(Math.max(60, Display.getDesktopDisplayMode().getFrequency()), mc.options.maxFramerate));
	}
}
