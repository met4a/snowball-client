package dev.snowballclient.scenebench;

import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;

import java.util.List;
import java.util.Random;

/** The benchmark's scenes. Positions match what {@link WorldBuilder} builds. */
final class Scenes {
	/** Clear of the platforms, which would keep the sky light off the camera. */
	private static final double VISTA_X = 100.5;
	private static final double VISTA_Y = 150;
	/** Full turns of the camera per second in the vista, so a 20 second run sees every direction once. */
	private static final double VISTA_TURNS = 1 / 20.0;
	private static final double FLIGHT_START_X = 400;
	/** Blocks per second, about the speed of an elytra with rockets. */
	private static final double FLIGHT_SPEED = 33;
	private static final int PARTICLES_PER_TICK = 240;

	private Scenes() {
	}

	static Scene byId(String id) {
		return switch (id) {
			case "terrain" -> new Terrain();
			case "entities" -> new Fixed("entities", WorldBuilder.CROWD_Z);
			case "blockentities" -> new Fixed("blockentities", WorldBuilder.SIGNS_Z);
			case "particles" -> new Particles();
			case "hud" -> new Hud("hud", false);
			case "inventory" -> new Hud("inventory", true);
			case "flight" -> new Flight();
			default -> throw new IllegalArgumentException("Unknown benchmark scene: " + id);
		};
	}

	private static void place(Minecraft mc, double x, double y, double z, double yaw, double pitch) {
		var player = mc.player;
		if (player == null) return;
		player.setDeltaMovement(0, 0, 0);
		player.snapTo(x, y, z, (float) yaw, (float) pitch);
		player.yHeadRot = player.yHeadRotO = (float) yaw;
		player.yBodyRot = player.yBodyRotO = (float) yaw;
	}

	/** Generated terrain from above, turning slowly through a full circle. */
	private static class Terrain implements Scene {
		@Override
		public String id() {
			return "terrain";
		}

		@Override
		public void camera(Minecraft mc, double seconds) {
			place(mc, VISTA_X, VISTA_Y, 0.5, seconds * VISTA_TURNS * 360, 14);
		}
	}

	/** A still camera at the edge of one of the built platforms, looking across and down it. */
	private record Fixed(String id, int z) implements Scene {
		@Override
		public void camera(Minecraft mc, double seconds) {
			place(mc, 0.5, WorldBuilder.PLATFORM_Y + 11, z - WorldBuilder.HALF + 0.5, 0, 24);
		}
	}

	/** A steady state of several thousand particles of five common kinds, spawned from a fixed seed. */
	private static final class Particles implements Scene {
		private static final List<ParticleOptions> KINDS = List.of(ParticleTypes.CAMPFIRE_COSY_SMOKE, ParticleTypes.FLAME,
				ParticleTypes.END_ROD, ParticleTypes.CRIT, ParticleTypes.LARGE_SMOKE);
		private final Random random = new Random(26_2);

		@Override
		public String id() {
			return "particles";
		}

		@Override
		public void camera(Minecraft mc, double seconds) {
			place(mc, 0.5, WorldBuilder.PLATFORM_Y + 11, WorldBuilder.EMPTY_Z - WorldBuilder.HALF + 0.5, 0, 24);
		}

		@Override
		public void tick(Minecraft mc, int tick) {
			for (int i = 0; i < PARTICLES_PER_TICK; i++) {
				mc.level.addParticle(KINDS.get(i % KINDS.size()), true, true,
						random.nextDouble() * 40 - 20, WorldBuilder.PLATFORM_Y + 1 + random.nextDouble() * 7,
						WorldBuilder.EMPTY_Z - WorldBuilder.HALF + 8 + random.nextDouble() * 40,
						(random.nextDouble() - 0.5) * 0.1, random.nextDouble() * 0.08, (random.nextDouble() - 0.5) * 0.1);
			}
		}

		@Override
		public void leave(Minecraft mc) {
			mc.particleEngine.clearParticles();
		}
	}

	/** Every Snowball HUD module with a full inventory, sidebar, effects and chat; optionally the inventory open over it. */
	private record Hud(String id, boolean inventoryOpen) implements Scene {
		private static final int CHAT_EVERY_TICKS = 40;

		@Override
		public void enter(Minecraft mc) {
			WorldBuilder.run(mc, WorldBuilder.HUD_ON);
			if (FabricLoader.getInstance().isModLoaded("snowballclient")) SnowballModules.enableHud();
			if (inventoryOpen) mc.gui.setScreen(new InventoryScreen(mc.player));
		}

		@Override
		public void camera(Minecraft mc, double seconds) {
			place(mc, 0.5, WorldBuilder.PLATFORM_Y + 11, WorldBuilder.EMPTY_Z - WorldBuilder.HALF + 0.5, 0, 24);
		}

		@Override
		public void tick(Minecraft mc, int tick) {
			if (tick % CHAT_EVERY_TICKS == 0) {
				Component line = Component.literal("<Player" + tick % 7 + "> benchmark chat line " + tick);
				//? if >=26.2 {
				mc.gui.hud.getChat().addClientSystemMessage(line);
				//?} else {
				/*mc.gui.getChat().addMessage(line);
				*///?}
			}
		}

		@Override
		public void leave(Minecraft mc) {
			if (inventoryOpen) mc.gui.setScreen(null);
			if (FabricLoader.getInstance().isModLoaded("snowballclient")) SnowballModules.restoreHud();
			WorldBuilder.run(mc, WorldBuilder.HUD_OFF);
			mc.gui.hud.getChat().clearMessages(true);
		}
	}

	/** Flies in a straight line into chunks the client has not loaded yet. */
	private static final class Flight implements Scene {
		@Override
		public String id() {
			return "flight";
		}

		@Override
		public void camera(Minecraft mc, double seconds) {
			place(mc, FLIGHT_START_X + seconds * FLIGHT_SPEED, VISTA_Y, 0.5, -90 + Math.sin(seconds * 0.35) * 12, 12);
		}
	}
}
