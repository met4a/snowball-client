package dev.snowballclient.client.mixin.perf;

import dev.snowballclient.client.perf.ClientTicks;
import dev.snowballclient.client.perf.Optimizations;
import net.minecraft.client.particle.Particle;
import net.minecraft.entity.Entity;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

/**
 * The light on a particle comes from the block it is in, and it only moves once per tick. Particles that
 * glow add to this value themselves, so they still brighten and fade on every frame.
 */
@Mixin(Particle.class)
public abstract class ParticleMixin extends Entity {
	@Unique
	private int snowball$lightTick = -1;
	@Unique
	private int snowball$light;

	private ParticleMixin(World world) {
		super(world);
	}

	@Override
	public int getLightmapCoordinates(float tickDelta) {
		if (!Optimizations.PARTICLE_LIGHT.on()) return super.getLightmapCoordinates(tickDelta);
		int tick = ClientTicks.now();
		if (snowball$lightTick != tick) {
			snowball$lightTick = tick;
			snowball$light = super.getLightmapCoordinates(tickDelta);
		}
		return snowball$light;
	}
}
