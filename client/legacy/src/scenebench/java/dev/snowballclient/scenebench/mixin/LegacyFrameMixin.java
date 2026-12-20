package dev.snowballclient.scenebench.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import dev.snowballclient.scenebench.LegacyBenchMod;
import dev.snowballclient.scenebench.LegacyRecorder;
import net.minecraft.client.MinecraftClient;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** The moments of a frame the benchmark times. Applied last, so it wins over a client's own menu frame cap. */
@Mixin(value = MinecraftClient.class, priority = 2000)
public class LegacyFrameMixin {
	private static final int UNLIMITED = 260;

	@Inject(method = "runGameLoop", at = @At("HEAD"))
	private void bench$frameStart(CallbackInfo ci) {
		LegacyRecorder.frameStart();
	}

	@Inject(method = "runGameLoop", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gl/Framebuffer;bind(Z)V"))
	private void bench$renderStart(CallbackInfo ci) {
		LegacyRecorder.renderStart();
	}

	@Inject(method = "runGameLoop", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/MinecraftClient;updateDisplay()V"))
	private void bench$beforeSubmit(CallbackInfo ci) {
		LegacyRecorder.beforeSubmit();
	}

	@Inject(method = "runGameLoop", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/MinecraftClient;updateDisplay()V", shift = At.Shift.AFTER))
	private void bench$afterPresent(CallbackInfo ci) {
		LegacyRecorder.afterPresent();
	}

	@Inject(method = "runGameLoop", at = @At("TAIL"))
	private void bench$frameEnd(CallbackInfo ci) {
		LegacyRecorder.frameEnd();
	}

	@Inject(method = "tick", at = @At("TAIL"))
	private void bench$tick(CallbackInfo ci) {
		LegacyBenchMod.tick();
	}

	@ModifyReturnValue(method = "getMaxFramerate", at = @At("RETURN"))
	private int bench$uncapMenu(int limit) {
		return LegacyRecorder.menuUncapped ? UNLIMITED : limit;
	}
}
