package dev.snowballclient.client.perf;

//? if >=26.2 {
import net.minecraft.client.PreferredGraphicsApi;

/**
 * What "Default" means under Graphics API in Video Settings: Vulkan first, where Minecraft itself would
 * try OpenGL first. A player who picked OpenGL or Vulkan keeps their pick.
 */
public final class DefaultBackend {
	private DefaultBackend() {
	}

	/**
	 * @param available whether Minecraft's own check found a graphics card that can run it on Vulkan
	 * @param lastStartWasClean false when the last start never reached the main menu
	 */
	public static boolean vulkanFirst(PreferredGraphicsApi chosen, boolean available, boolean lastStartWasClean) {
		return Optimizations.VULKAN_DEFAULT.on() && chosen == PreferredGraphicsApi.DEFAULT && available && lastStartWasClean;
	}

	/**
	 * After a failed start Minecraft moves Vulkan back to Default, and Default to OpenGL. With Default
	 * meaning Vulkan the first of those would only fail again, so it goes on to OpenGL as well.
	 */
	public static boolean settleOnOpenGl(PreferredGraphicsApi chosen, boolean lastStartWasClean) {
		return Optimizations.VULKAN_DEFAULT.on() && chosen == PreferredGraphicsApi.DEFAULT && !lastStartWasClean;
	}
}
//?}
