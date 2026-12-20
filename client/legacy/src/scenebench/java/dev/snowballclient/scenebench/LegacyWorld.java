package dev.snowballclient.scenebench;

import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.LevelGeneratorType;
import net.minecraft.world.level.LevelInfo;

import java.util.ArrayList;
import java.util.List;

/** The 1.8.9 benchmark world: the same places as on the newer versions, built with that version's commands. */
final class LegacyWorld {
	static final int PLATFORM_Y = 220;
	static final int HALF = 32;
	static final int CROWD_Z = 300;
	static final int SIGNS_Z = -300;
	static final int EMPTY_Z = 0;
	private static final long SEED = 2_620_2026L;

	static final List<String> HUD_ON = List.of(
			"replaceitem entity @p slot.armor.head diamond_helmet", "replaceitem entity @p slot.armor.chest diamond_chestplate 1 0 {ench:[{id:0,lvl:4}]}",
			"replaceitem entity @p slot.armor.legs diamond_leggings", "replaceitem entity @p slot.armor.feet diamond_boots 1 0 {ench:[{id:0,lvl:4}]}",
			"replaceitem entity @p slot.hotbar.0 diamond_sword 1 0 {ench:[{id:16,lvl:5}]}", "replaceitem entity @p slot.hotbar.1 bow 1 0 {ench:[{id:48,lvl:5}]}",
			"replaceitem entity @p slot.hotbar.2 golden_apple 64", "replaceitem entity @p slot.hotbar.3 ender_pearl 16",
			"replaceitem entity @p slot.hotbar.4 cooked_beef 64", "replaceitem entity @p slot.hotbar.5 compass",
			"replaceitem entity @p slot.hotbar.6 clock", "replaceitem entity @p slot.hotbar.7 chest 64", "replaceitem entity @p slot.hotbar.8 fishing_rod",
			"give @p stone 1728", "give @p golden_apple 576 1",
			"effect @p speed 100000 1 true", "effect @p strength 100000 1 true", "effect @p night_vision 100000 0 true",
			"scoreboard objectives add bench dummy Benchmark", "scoreboard objectives setdisplay sidebar bench",
			"scoreboard players set line_one bench 12", "scoreboard players set line_two bench 11", "scoreboard players set line_three bench 10",
			"scoreboard players set line_four bench 9", "scoreboard players set line_five bench 8", "scoreboard players set line_six bench 7",
			"scoreboard players set line_seven bench 6", "scoreboard players set line_eight bench 5", "scoreboard players set line_nine bench 4",
			"scoreboard players set line_ten bench 3", "scoreboard players set line_eleven bench 2", "scoreboard players set line_twelve bench 1");
	static final List<String> HUD_OFF = List.of("clear @p", "effect @p clear", "scoreboard objectives remove bench");

	private static final List<String> FREEZE = List.of("gamerule doDaylightCycle false", "gamerule doMobSpawning false", "gamerule randomTickSpeed 0",
			"gamerule doFireTick false", "gamerule sendCommandFeedback false", "time set 6000", "weather clear 1000000",
			// Otherwise the "open your inventory" hint covers a corner of every scene.
			"achievement give achievement.openInventory");
	private static final String[] MOBS = {"Cow", "Sheep", "Pig", "PigZombie", "Creeper", "Villager", "Spider", "Enderman", "EntityHorse", "VillagerGolem"};
	private static final int CROWD_SIDE = 20;
	private static final double CROWD_SPACING = 2.5;
	private static final int FIELD_SIDE = 30;

	private LegacyWorld() {
	}

	/** Opens the benchmark world, making it first when it does not exist yet. */
	static void open(MinecraftClient mc) {
		mc.startIntegratedServer(BenchConfig.WORLD, BenchConfig.WORLD,
				new LevelInfo(SEED, LevelInfo.GameMode.CREATIVE, true, false, LevelGeneratorType.DEFAULT).enableCommands());
	}

	/** Runs commands on the server thread, as the server. */
	static void run(MinecraftClient mc, List<String> commands) {
		MinecraftServer server = mc.getServer();
		if (server == null) throw new IllegalStateException("The benchmark world is not open");
		server.submit(() -> {
			for (String command : commands) server.getCommandManager().execute(server, command);
		});
	}

	static void freeze(MinecraftClient mc) {
		run(mc, FREEZE);
	}

	static void platform(MinecraftClient mc, int z) {
		run(mc, List.of("fill " + -HALF + " " + PLATFORM_Y + " " + (z - HALF) + " " + HALF + " " + PLATFORM_Y + " " + (z + HALF) + " stone"));
	}

	static void crowd(MinecraftClient mc) {
		List<String> commands = new ArrayList<>();
		for (int i = 0; i < CROWD_SIDE * CROWD_SIDE; i++) {
			double x = (i % CROWD_SIDE - CROWD_SIDE / 2.0) * CROWD_SPACING;
			double z = CROWD_Z - HALF + 10 + (double) (i / CROWD_SIDE) * CROWD_SPACING;
			commands.add("summon " + MOBS[(i * 7 + i / CROWD_SIDE) % MOBS.length] + " " + x + " " + (PLATFORM_Y + 1) + " " + z
					+ " {NoAI:1b,Silent:1b,Invulnerable:1b,PersistenceRequired:1b,Rotation:[" + (i * 37 % 360) + "f,0f]}");
		}
		run(mc, commands);
	}

	static void signField(MinecraftClient mc) {
		List<String> commands = new ArrayList<>();
		for (int i = 0; i < FIELD_SIDE * FIELD_SIDE; i++) {
			int x = (i % FIELD_SIDE - FIELD_SIDE / 2) * 2;
			int z = SIGNS_Z - HALF + 4 + i / FIELD_SIDE * 2;
			String at = "setblock " + x + " " + (PLATFORM_Y + 1) + " " + z + " ";
			commands.add(at + switch (i % 3) {
				case 0 -> "standing_sign 8 replace {Text1:\"{text:\\\"Sign " + i + "\\\"}\",Text2:\"{text:\\\"second line\\\"}\",Text3:\"{text:\\\"third line\\\"}\",Text4:\"{text:\\\"fourth line\\\"}\"}";
				case 1 -> "chest 2";
				default -> "standing_banner 8 replace {Base:15,Patterns:[{Pattern:\"cre\",Color:1},{Pattern:\"bo\",Color:4}]}";
			});
		}
		run(mc, commands);
	}

	static void place(MinecraftClient mc, double x, double y, double z, double yaw, double pitch) {
		PlayerEntity player = mc.player;
		if (player == null) return;
		player.abilities.flying = true;
		player.velocityX = player.velocityY = player.velocityZ = 0;
		player.refreshPositionAndAngles(x, y, z, (float) yaw, (float) pitch);
		player.prevYaw = (float) yaw;
		player.prevPitch = (float) pitch;
		player.headYaw = player.prevHeadYaw = (float) yaw;
		player.bodyYaw = player.prevBodyYaw = (float) yaw;
	}
}
