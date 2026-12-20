package dev.snowballclient.client.mixin.perf;

import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import dev.snowballclient.client.perf.Optimizations;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

/**
 * OpenGL only: a clear leaves its framebuffer bound instead of switching back to the window's. The
 * next pass binds its own straight after, and a switch costs the driver as much as many draws.
 */
@Mixin(targets = "com.mojang.blaze3d.opengl.GlCommandEncoder")
public abstract class GlCommandEncoderMixin {
	@Unique
	private static final String CLEAR = "clearColorAndDepthTextures(Lcom/mojang/blaze3d/textures/GpuTexture;"
			//? if >=26.2 {
			+ "Lorg/joml/Vector4fc;"
			//?} else {
			/*+ "I"
			*///?}
			+ "Lcom/mojang/blaze3d/textures/GpuTexture;D";

	@WrapWithCondition(method = {"clearColorTexture", CLEAR + ")V", CLEAR + "IIII)V"},
			at = @At(value = "INVOKE", target = "Lcom/mojang/blaze3d/opengl/GlStateManager;_glBindFramebuffer(II)V"))
	private boolean snowball$leaveBound(int target, int framebuffer) {
		return framebuffer != 0 || !Optimizations.FRAMEBUFFERS.on();
	}
}
