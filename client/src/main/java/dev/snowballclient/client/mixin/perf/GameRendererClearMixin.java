package dev.snowballclient.client.mixin.perf;

import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.systems.CommandEncoder;
import com.mojang.blaze3d.textures.GpuTexture;
import dev.snowballclient.client.perf.Optimizations;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GameRenderer;
import org.joml.Vector4fc;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

import java.util.Optional;
import java.util.OptionalDouble;
import java.util.OptionalInt;

/**
 * The whole-screen clears of a frame: one that is repeated straight away is skipped, and the depth ones are
 * made cheaper. In 1.21.11 the first kind is in {@code Minecraft}, see MinecraftClearMixin.
 */
@Mixin(GameRenderer.class)
public abstract class GameRendererClearMixin {
	@Shadow
	@Final
	private Minecraft minecraft;
	//? if >=26.2 {
	@Shadow
	@Final
	private RenderTarget mainRenderTarget;

	/** In a world the frame is cleared here, and again with the fog colour before anything has been drawn. */
	@WrapWithCondition(method = "render", at = @At(value = "INVOKE",
			target = "Lcom/mojang/blaze3d/systems/CommandEncoder;clearColorAndDepthTextures(Lcom/mojang/blaze3d/textures/GpuTexture;Lorg/joml/Vector4fc;Lcom/mojang/blaze3d/textures/GpuTexture;D)V"))
	private boolean snowball$clearOnce(CommandEncoder encoder, GpuTexture colour, Vector4fc clearColour, GpuTexture depth, double clearDepth,
									   @Local(argsOnly = true) boolean advanceGameTime) {
		return !Optimizations.FRAMEBUFFERS.on() || !advanceGameTime || minecraft.level == null || !minecraft.isGameLoadFinished();
	}
	//?}

	/**
	 * Clearing only the depth attaches the texture to a shared framebuffer and detaches it again,
	 * which makes the driver check that framebuffer afresh. An empty pass that clears as it starts
	 * uses the framebuffer the next pass needs anyway.
	 */
	@WrapOperation(method = {"render", "renderLevel"}, at = @At(value = "INVOKE",
			target = "Lcom/mojang/blaze3d/systems/CommandEncoder;clearDepthTexture(Lcom/mojang/blaze3d/textures/GpuTexture;D)V"))
	private void snowball$clearDepthInPass(CommandEncoder encoder, GpuTexture depth, double clearDepth, Operation<Void> original) {
		//? if <26.2
		/*RenderTarget mainRenderTarget = minecraft.getMainRenderTarget();*/
		if (!Optimizations.FRAMEBUFFERS.on() || depth != mainRenderTarget.getDepthTexture()) {
			original.call(encoder, depth, clearDepth);
			return;
		}
		encoder.createRenderPass(() -> "Clear depth", mainRenderTarget.getColorTextureView(),
				//? if >=26.2 {
				Optional.empty(),
				//?} else {
				/*OptionalInt.empty(),
				*///?}
				mainRenderTarget.getDepthTextureView(), OptionalDouble.of(clearDepth)).close();
	}
}
