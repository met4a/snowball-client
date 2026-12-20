package dev.snowballclient.scenebench;

import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
//? if <26.2
/*import net.minecraft.world.level.gamerules.GameRules;*/
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;

import java.util.ArrayList;
import java.util.List;

/** Builds the benchmark world once ({@code -Dsnowball.scenes=prepare}); every measured run restores a copy of it. */
final class WorldBuilder {
	static final int PLATFORM_Y = 220;
	static final int HALF = 32;
	static final int CROWD_Z = 300;
	static final int SIGNS_Z = -300;
	static final int EMPTY_Z = 0;
	private static final long SEED = 2_620_2026L;
	/** Pre-generated area, in blocks: the vista and the flight, plus 32 chunks of view on every side. */
	private static final int GENERATE_X = 780, GENERATE_Z = 0, GENERATE_RADIUS_X = 1440, GENERATE_RADIUS_Z = 640;

	static final List<String> HUD_ON = List.of(
			"item replace entity @p armor.head with diamond_helmet", "item replace entity @p armor.chest with diamond_chestplate[enchantments={protection:4}]",
			"item replace entity @p armor.legs with diamond_leggings", "item replace entity @p armor.feet with diamond_boots[enchantments={protection:4}]",
			"item replace entity @p weapon.offhand with shield", "item replace entity @p hotbar.0 with diamond_sword[enchantments={sharpness:5}]",
			"item replace entity @p hotbar.1 with bow[enchantments={power:5}]", "item replace entity @p hotbar.2 with golden_apple 64",
			"item replace entity @p hotbar.3 with ender_pearl 16", "item replace entity @p hotbar.4 with cooked_beef 64",
			"item replace entity @p hotbar.5 with compass", "item replace entity @p hotbar.6 with clock",
			"item replace entity @p hotbar.7 with chest 64", "item replace entity @p hotbar.8 with totem_of_undying",
			"give @p stone 1728", "give @p enchanted_golden_apple 576",
			"effect give @p speed infinite 1 true", "effect give @p strength infinite 1 true", "effect give @p night_vision infinite 0 true",
			"scoreboard objectives add bench dummy \"Benchmark\"", "scoreboard objectives setdisplay sidebar bench",
			"scoreboard players set line_one bench 12", "scoreboard players set line_two bench 11", "scoreboard players set line_three bench 10",
			"scoreboard players set line_four bench 9", "scoreboard players set line_five bench 8", "scoreboard players set line_six bench 7",
			"scoreboard players set line_seven bench 6", "scoreboard players set line_eight bench 5", "scoreboard players set line_nine bench 4",
			"scoreboard players set line_ten bench 3", "scoreboard players set line_eleven bench 2", "scoreboard players set line_twelve bench 1");
	static final List<String> HUD_OFF = List.of("clear @p", "effect clear @p", "scoreboard objectives remove bench");

	private static final List<String> FREEZE = List.of(
			"gamerule advance_time false", "gamerule advance_weather false", "gamerule spawn_mobs false", "gamerule random_tick_speed 0",
			"gamerule fire_spread_radius_around_player 0", "gamerule send_command_feedback false", "time set 6000", "weather clear");
	private static final String[] MOBS = {"cow", "sheep", "pig", "husk", "creeper", "villager", "spider", "enderman", "horse", "iron_golem"};
	private static final int CROWD_SIDE = 20;
	private static final double CROWD_SPACING = 2.5;
	private static final int FIELD_SIDE = 30;

	private WorldBuilder() {
	}

	static void create(Minecraft mc) {
		//? if >=26.2 {
		LevelSettings settings = new LevelSettings(BenchConfig.WORLD, GameType.CREATIVE,
				new LevelSettings.DifficultySettings(Difficulty.NORMAL, false, false), true, WorldDataConfiguration.DEFAULT);
		//?} else {
		/*LevelSettings settings = new LevelSettings(BenchConfig.WORLD, GameType.CREATIVE, false, Difficulty.NORMAL, true,
				new GameRules(WorldDataConfiguration.DEFAULT.enabledFeatures()), WorldDataConfiguration.DEFAULT);
		*///?}
		mc.createWorldOpenFlows().createFreshLevel(BenchConfig.WORLD, settings, new WorldOptions(SEED, true, false),
				WorldPresets::createNormalWorldDimensions, mc.gui.screen());
	}

	/** Runs commands on the server thread, as the server, at the first player. */
	static void run(Minecraft mc, List<String> commands) {
		MinecraftServer server = mc.getSingleplayerServer();
		if (server == null) throw new IllegalStateException("The benchmark world is not open");
		server.execute(() -> {
			for (String command : commands) server.getCommands().performPrefixedCommand(server.createCommandSourceStack(), command);
		});
	}

	static void freeze(Minecraft mc) {
		run(mc, FREEZE);
	}

	static void platform(Minecraft mc, int z) {
		run(mc, List.of("forceload add " + -HALF + " " + (z - HALF) + " " + HALF + " " + (z + HALF),
				"fill " + -HALF + " " + PLATFORM_Y + " " + (z - HALF) + " " + HALF + " " + PLATFORM_Y + " " + (z + HALF) + " smooth_stone"));
	}

	static void crowd(Minecraft mc) {
		List<String> commands = new ArrayList<>();
		for (int i = 0; i < CROWD_SIDE * CROWD_SIDE; i++) {
			double x = (i % CROWD_SIDE - CROWD_SIDE / 2.0) * CROWD_SPACING;
			double z = CROWD_Z - HALF + 10 + (double) (i / CROWD_SIDE) * CROWD_SPACING;
			commands.add("summon " + MOBS[(i * 7 + i / CROWD_SIDE) % MOBS.length] + " " + x + " " + (PLATFORM_Y + 1) + " " + z
					+ " {NoAI:1b,Silent:1b,Invulnerable:1b,PersistenceRequired:1b,Rotation:[" + (i * 37 % 360) + "f,0f]}");
		}
		run(mc, commands);
	}

	static void signField(Minecraft mc) {
		List<String> commands = new ArrayList<>();
		for (int i = 0; i < FIELD_SIDE * FIELD_SIDE; i++) {
			int x = (i % FIELD_SIDE - FIELD_SIDE / 2) * 2;
			int z = SIGNS_Z - HALF + 4 + i / FIELD_SIDE * 2;
			String at = "setblock " + x + " " + (PLATFORM_Y + 1) + " " + z + " ";
			commands.add(at + switch (i % 3) {
				case 0 -> "oak_sign[rotation=8]{front_text:{messages:[\"Sign " + i + "\",\"second line\",\"third line\",\"fourth line\"]}}";
				case 1 -> "chest[facing=north]";
				default -> "white_banner[rotation=8]{patterns:[{pattern:\"minecraft:creeper\",color:\"red\"},{pattern:\"minecraft:border\",color:\"blue\"}]}";
			});
		}
		run(mc, commands);
	}

	static void releaseForcedChunks(Minecraft mc) {
		run(mc, List.of("forceload remove all"));
	}

	/** Starts Chunky, which the prepare run needs in its mods folder. */
	static void startGenerating() {
		if (!FabricLoader.getInstance().isModLoaded("chunky")) throw new IllegalStateException("Preparing the world needs the Chunky mod");
		boolean started = (Boolean) chunky("startTask", new Class<?>[]{String.class, String.class, double.class, double.class, double.class, double.class, String.class},
				"minecraft:overworld", "rectangle", (double) GENERATE_X, (double) GENERATE_Z, (double) GENERATE_RADIUS_X, (double) GENERATE_RADIUS_Z, "region");
		if (!started) throw new IllegalStateException("Chunky refused to start");
	}

	static boolean generating() {
		return (Boolean) chunky("isRunning", new Class<?>[]{String.class}, "minecraft:overworld");
	}

	/** Chunky is only in the prepare run, so it is called by name instead of compiled against. */
	private static Object chunky(String method, Class<?>[] types, Object... args) {
		try {
			Object chunky = Class.forName("org.popcraft.chunky.ChunkyProvider").getMethod("get").invoke(null);
			Object api = chunky.getClass().getMethod("getApi").invoke(chunky);
			return Class.forName("org.popcraft.chunky.api.ChunkyAPI").getMethod(method, types).invoke(api, args);
		} catch (ReflectiveOperationException e) {
			throw new IllegalStateException("Could not call Chunky." + method, e);
		}
	}
}
