package dev.snowballclient.client.mixin.perf;

import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import com.mojang.blaze3d.opengl.GlStateManager;
import dev.snowballclient.client.perf.Optimizations;
import org.lwjgl.opengl.GL33C;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * OpenGL only: a finished render pass leaves its framebuffer bound too, and the window's own one is
 * bound once, before the frame is shown, where recorders and overlays expect it. ImmediatelyFast
 * does the same, so this stays out when that is installed.
 */
@Mixin(targets = "com.mojang.blaze3d.opengl.GlCommandEncoder")
public abstract class GlPassMixin {
	@Unique
	//? if >=26.2 {
	private static final String END_OF_PASS = "submitRenderPass";
	//?} else {
	/*private static final String END_OF_PASS = "finishRenderPass";
	*///?}

	@WrapWithCondition(method = END_OF_PASS, at = @At(value = "INVOKE", target = "Lcom/mojang/blaze3d/opengl/GlStateManager;_glBindFramebuffer(II)V"))
	private boolean snowball$leaveBound(int target, int framebuffer) {
		return framebuffer != 0 || !Optimizations.PASS_SWITCHES.on();
	}

	@Inject(method = "presentTexture", at = @At("HEAD"))
	private void snowball$bindWindow(CallbackInfo ci) {
		if (Optimizations.PASS_SWITCHES.on()) GlStateManager._glBindFramebuffer(GL33C.GL_FRAMEBUFFER, 0);
	}
}
