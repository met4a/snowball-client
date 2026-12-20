package dev.snowballclient.scenebench.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.mojang.blaze3d.platform.FramerateLimitTracker;
import dev.snowballclient.scenebench.FrameRecorder;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Lifts the menu frame cap for the {@code menufree} measurement. At 60 FPS the graphics card lowers its clocks,
 * which makes a cheap page look as slow as an expensive one. Applied last, so it wins over a client's own menu cap.
 */
@Mixin(value = FramerateLimitTracker.class, priority = 2000)
public class MenuFrameLimitMixin {
	private static final int UNLIMITED = 260;

	@ModifyReturnValue(method = "getFramerateLimit", at = @At("RETURN"))
	private int bench$uncapMenu(int limit) {
		return FrameRecorder.menuUncapped ? UNLIMITED : limit;
	}
}
