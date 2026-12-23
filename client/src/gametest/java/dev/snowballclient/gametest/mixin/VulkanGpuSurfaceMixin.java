package dev.snowballclient.gametest.mixin;

import org.spongepowered.asm.mixin.Mixin;
//? if >=26.2 {
import org.lwjgl.vulkan.VkImageBlit;
import org.lwjgl.vulkan.VkOffset3D;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;
//?}

/**
 * Lets the game tests run on Vulkan. Fabric's test API copies each frame to the window at the window's
 * new size, also in the frame where the image behind the window still has its old one. When a test makes
 * the window bigger that writes past the image, and the driver ends the game (VK_ERROR_DEVICE_LOST).
 * Minecraft's own copy keeps inside the image; this does the same for the test API's.
 */
@Mixin(targets = "com.mojang.blaze3d.vulkan.VulkanGpuSurface")
abstract class VulkanGpuSurfaceMixin {
	//? if >=26.2 {
	@Shadow
	private int swapchainWidth;
	@Shadow
	private int swapchainHeight;

	@ModifyArg(method = "blitFromTexture", at = @At(value = "INVOKE",
			target = "Lorg/lwjgl/vulkan/VK12;vkCmdBlitImage(Lorg/lwjgl/vulkan/VkCommandBuffer;JIJILorg/lwjgl/vulkan/VkImageBlit$Buffer;I)V"))
	private VkImageBlit.Buffer snowball$stayInsideTheImage(VkImageBlit.Buffer region) {
		for (int corner = 0; corner < 2; corner++) {
			VkOffset3D to = region.dstOffsets(corner);
			to.set(Math.min(to.x(), swapchainWidth), Math.min(to.y(), swapchainHeight), to.z());
		}
		return region;
	}
	//?}
}
