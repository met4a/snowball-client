package dev.snowballclient.client.mixin.perf;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.snowballclient.client.perf.Optimizations;
//? if >=26.2 {
import net.minecraft.client.renderer.state.level.QuadParticleRenderState;
//?} else {
/*import net.minecraft.client.renderer.state.QuadParticleRenderState;
*///?}
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

import java.util.Map;
import java.util.function.Function;

/**
 * Particles are collected one by one, each looking its layer up in a map, though nearly all of them
 * share the layer of the one before. Layers are never removed from that map, so the last one found
 * stays right.
 */
@Mixin(QuadParticleRenderState.class)
public abstract class QuadParticleRenderStateMixin {
	@Unique
	private Object snowball$layer;
	@Unique
	private Object snowball$storage;

	@WrapOperation(method = "add", at = @At(value = "INVOKE", target = "Ljava/util/Map;computeIfAbsent(Ljava/lang/Object;Ljava/util/function/Function;)Ljava/lang/Object;"))
	private Object snowball$sameLayer(Map<?, ?> particles, Object layer, Function<?, ?> create, Operation<Object> original) {
		if (layer == snowball$layer && Optimizations.PARTICLE_LIGHT.on()) return snowball$storage;
		snowball$storage = original.call(particles, layer, create);
		snowball$layer = layer;
		return snowball$storage;
	}
}
