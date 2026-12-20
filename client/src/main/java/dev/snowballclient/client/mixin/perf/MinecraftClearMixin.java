package dev.snowballclient.client.mixin.perf;

//? if <26.2 {
/*import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import com.llamalad7.mixinextras.sugar.Local;
import com.mojang.blaze3d.systems.CommandEncoder;
import com.mojang.blaze3d.textures.GpuTexture;
import dev.snowballclient.client.perf.Optimizations;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

// Before 26.2 the first clear of a frame is here. In a world the level clears again with the fog colour
// before anything has been drawn, so this one is skipped.
@Mixin(Minecraft.class)
public abstract class MinecraftClearMixin {
	@Shadow
	public ClientLevel level;
	@Shadow
	public boolean noRender;

	@Shadow
	public abstract boolean isGameLoadFinished();

	@WrapWithCondition(method = "runTick", at = @At(value = "INVOKE",
			target = "Lcom/mojang/blaze3d/systems/CommandEncoder;clearColorAndDepthTextures(Lcom/mojang/blaze3d/textures/GpuTexture;ILcom/mojang/blaze3d/textures/GpuTexture;D)V"))
	private boolean snowball$clearOnce(CommandEncoder encoder, GpuTexture colour, int clearColour, GpuTexture depth, double clearDepth,
									   @Local(argsOnly = true) boolean advanceGameTime) {
		return !Optimizations.FRAMEBUFFERS.on() || !advanceGameTime || noRender || level == null || !isGameLoadFinished();
	}
}
*///?}
