package dev.snowballclient.client.mixin.perf;

import dev.snowballclient.client.perf.ClientTicks;
import dev.snowballclient.client.perf.Optimizations;
import net.minecraft.client.particle.Particle;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Minecraft looks up the light at a particle's position every frame, though that position only
 * changes when the particle ticks. The answer is kept until the next tick.
 */
@Mixin(Particle.class)
public abstract class ParticleMixin {
	@Unique
	//? if >=26.2 {
	private static final String LIGHT = "getLightCoords";
	//?} else {
	/*private static final String LIGHT = "getLightColor";
	*///?}
	@Unique
	private int snowball$lightTick = -1;
	@Unique
	private int snowball$light;

	@Inject(method = LIGHT, at = @At("HEAD"), cancellable = true)
	private void snowball$sameTick(float partialTick, CallbackInfoReturnable<Integer> cir) {
		if (snowball$lightTick == ClientTicks.now() && Optimizations.PARTICLE_LIGHT.on()) cir.setReturnValue(snowball$light);
	}

	@Inject(method = LIGHT, at = @At("RETURN"))
	private void snowball$remember(float partialTick, CallbackInfoReturnable<Integer> cir) {
		snowball$light = cir.getReturnValueI();
		snowball$lightTick = ClientTicks.now();
	}
}
