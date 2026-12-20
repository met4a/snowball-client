package dev.snowballclient.client.platform;

import dev.snowballclient.client.SnowballClient;
import dev.snowballclient.client.gui.TitleMenuView;
import dev.snowballclient.client.module.ModuleRegistry;
import com.mojang.blaze3d.platform.FramerateLimitTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.TitleScreen;

/**
 * Shows Snowball's main menu wherever Minecraft would show its title screen. The swap happens in
 * setScreen (see SetScreenMixin), so returning to the title from any other screen lands here too.
 */
public final class SnowballTitle {
	/** The monitor's, read when the menu opens rather than every frame. */
	private static int refreshRate;

	private SnowballTitle() {
	}

	public static Screen replace(Screen screen) {
		if (!(screen instanceof TitleScreen)) return screen;
		SnowballClient client = SnowballClient.get();
		if (client == null || ModuleRegistry.INTERFACE == null || !ModuleRegistry.INTERFACE.customMainMenu.isOn()) return screen;
		refreshRate = Minecraft.getInstance().getWindow().getRefreshRate();
		return new ViewScreen(new TitleMenuView(client, new MinecraftTitleActions()), null);
	}

	/**
	 * Minecraft holds every menu outside a world at 60 frames a second. With the player turning under the
	 * mouse, Snowball's goes up to what the monitor shows, and never past the player's own limit.
	 */
	public static int frameLimit(int limit, FramerateLimitTracker tracker) {
		Minecraft mc = Minecraft.getInstance();
		if (refreshRate <= limit || mc.level != null || tracker.getThrottleReason() != FramerateLimitTracker.FramerateThrottleReason.OUT_OF_LEVEL_MENU) return limit;
		if (!(mc.gui.screen() instanceof ViewScreen screen && screen.view() instanceof TitleMenuView)) return limit;
		return Math.max(limit, Math.min(refreshRate, mc.options.framerateLimit().get()));
	}
}
