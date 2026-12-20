package dev.snowballclient.scenebench.mixin;

//? if >=26.2 {
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.blaze3d.systems.GpuSurface;
//?}
import dev.snowballclient.scenebench.FrameRecorder;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Marks where a frame starts, where the CPU has finished recording it, and where it has been presented. */
@Mixin(Minecraft.class)
public class MinecraftFrameMixin {
	@Inject(method = "runTick", at = @At("HEAD"))
	private void bench$frameStart(boolean advanceGameTime, CallbackInfo ci) {
		FrameRecorder.frameStart();
	}

	//? if >=26.2 {
	@Inject(method = "renderFrame", at = @At("HEAD"))
	private void bench$renderStart(boolean advanceGameTime, CallbackInfo ci) {
		FrameRecorder.renderStart();
	}

	/** On Vulkan a GPU-bound frame can wait here, for a swapchain image, so it is not CPU work. */
	@WrapOperation(method = "renderFrame", at = @At(value = "INVOKE", target = "Lcom/mojang/blaze3d/systems/GpuSurface;acquireNextTexture()V"))
	private void bench$acquire(GpuSurface surface, Operation<Void> original) {
		long start = System.nanoTime();
		original.call(surface);
		FrameRecorder.waited(System.nanoTime() - start);
	}

	@Inject(method = "renderFrame", at = @At(value = "INVOKE", target = "Lcom/mojang/blaze3d/systems/CommandEncoder;submit()V"))
	private void bench$beforeSubmit(boolean advanceGameTime, CallbackInfo ci) {
		FrameRecorder.beforeSubmit();
	}

	@Inject(method = "renderFrame", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/LevelRenderer;endFrame()V"))
	private void bench$afterPresent(boolean advanceGameTime, CallbackInfo ci) {
		FrameRecorder.afterPresent();
	}
	//?} else {
	/*@Inject(method = "runTick", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/Minecraft;getMainRenderTarget()Lcom/mojang/blaze3d/pipeline/RenderTarget;"))
	private void bench$renderStart(boolean advanceGameTime, CallbackInfo ci) {
		FrameRecorder.renderStart();
	}

	@Inject(method = "runTick", at = @At(value = "INVOKE", target = "Lcom/mojang/blaze3d/platform/Window;updateDisplay(Lcom/mojang/blaze3d/TracyFrameCapture;)V"))
	private void bench$beforeSubmit(boolean advanceGameTime, CallbackInfo ci) {
		FrameRecorder.beforeSubmit();
	}

	@Inject(method = "runTick", at = @At(value = "INVOKE", target = "Lcom/mojang/blaze3d/platform/Window;updateDisplay(Lcom/mojang/blaze3d/TracyFrameCapture;)V", shift = At.Shift.AFTER))
	private void bench$afterPresent(boolean advanceGameTime, CallbackInfo ci) {
		FrameRecorder.afterPresent();
	}
	*///?}

	@Inject(method = "runTick", at = @At("TAIL"))
	private void bench$frameEnd(boolean advanceGameTime, CallbackInfo ci) {
		FrameRecorder.frameEnd();
	}
}
