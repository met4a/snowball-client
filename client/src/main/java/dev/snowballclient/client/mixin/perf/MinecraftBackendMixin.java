package dev.snowballclient.client.mixin.perf;

//? if >=26.2 {
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.mojang.blaze3d.systems.BackendCreationException;
import com.mojang.blaze3d.systems.GpuBackend;
import dev.snowballclient.client.perf.DefaultBackend;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Options;
import net.minecraft.client.PreferredGraphicsApi;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

// The one place Minecraft turns the Graphics API setting into the backends it tries, in order. On
// Default it has just checked for Vulkan and kept the reason if there is none. OpenGL stays second,
// so a card that passes the check and still fails gets it in the same start.
@Mixin(Minecraft.class)
public abstract class MinecraftBackendMixin {
	@Shadow
	@Final
	public Options options;
	@Shadow
	private BackendCreationException backendCreationException;

	@WrapOperation(method = "<init>", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/client/PreferredGraphicsApi;getBackendsToTry()[Lcom/mojang/blaze3d/systems/GpuBackend;"))
	private GpuBackend[] snowball$vulkanByDefault(PreferredGraphicsApi chosen, Operation<GpuBackend[]> original,
												  @Local(name = "lastStartWasClean") boolean lastStartWasClean) {
		if (DefaultBackend.settleOnOpenGl(chosen, lastStartWasClean)) options.preferredGraphicsBackend().set(PreferredGraphicsApi.OPENGL);
		return original.call(DefaultBackend.vulkanFirst(chosen, backendCreationException == null, lastStartWasClean) ? PreferredGraphicsApi.VULKAN : chosen);
	}
}
//?}
