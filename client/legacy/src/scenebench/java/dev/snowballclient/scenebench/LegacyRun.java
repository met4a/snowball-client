package dev.snowballclient.scenebench;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonPrimitive;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.block.Block;
import net.minecraft.block.Blocks;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.ingame.SurvivalInventoryScreen;
import net.minecraft.client.particle.ParticleType;
import net.minecraft.client.util.ScreenshotUtils;
import net.minecraft.text.LiteralText;
import org.lwjgl.opengl.Display;
import org.lwjgl.opengl.GL11;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.lang.management.GarbageCollectorMXBean;
import java.lang.management.ManagementFactory;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Random;

/**
 * One 1.8.9 benchmark launch from start to exit, with the scenes, the result file and the steps of the newer
 * versions' BenchRun. There is no flight scene: without Chunky the chunks ahead of the player would have to be
 * generated while it is measured.
 */
final class LegacyRun {
	private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
	private static final double TITLE_SETTLE = 5;
	private static final double MENU_MEASURE = 10;
	private static final double STEP_TIMEOUT = 240;
	private static final double VISTA_TURNS = 1 / 20.0;
	private static final int PARTICLES_PER_TICK = 240;
	private static final int CHAT_EVERY_TICKS = 40;
	private static final int RELOADS = 5;

	/** Returns true once the step is complete; {@code seconds} counts from when the step began. */
	private interface Step {
		boolean frame(double seconds);
	}

	private record Named(String name, double timeout, Step step) {
	}

	private final BenchConfig config;
	private final Deque<Named> steps = new ArrayDeque<>();
	private final JsonObject result = new JsonObject();
	private final JsonArray sceneResults = new JsonArray();
	private final Random random = new Random(26_2);
	private long stepStart;
	private String scene;
	private int sceneTick;
	private int unfocusedFrames;

	LegacyRun(BenchConfig config) {
		this.config = config;
		result.addProperty("jvm_start_ms", ManagementFactory.getRuntimeMXBean().getStartTime());
		add("title", STEP_TIMEOUT, s -> {
			if (MinecraftClient.getInstance().currentScreen == null) return false;
			result.addProperty("title_ms", System.currentTimeMillis());
			result.addProperty("title_screen", client().currentScreen.getClass().getName());
			result.addProperty("gl_query_ns", GlSync.nanosPerQuery());
			return true;
		});
		if (config.scenes().contains("prepare")) prepare();
		else measure();
		add("finish", STEP_TIMEOUT, s -> {
			finish();
			return true;
		});
	}

	/** The mod starts before the game's own instance is complete, so nothing is kept from it. */
	private static MinecraftClient client() {
		return MinecraftClient.getInstance();
	}

	private void add(String name, double timeout, Step step) {
		steps.add(new Named(name, timeout, step));
	}

	private void once(String name, Runnable action) {
		add(name, STEP_TIMEOUT, s -> {
			action.run();
			return true;
		});
	}

	void tick() {
		if (scene == null || client().world == null) return;
		int tick = sceneTick++;
		if (scene.equals("particles")) particles();
		if ((scene.equals("hud") || scene.equals("inventory")) && tick % CHAT_EVERY_TICKS == 0) {
			client().inGameHud.getChatHud().addMessage(new LiteralText("<Player" + tick % 7 + "> benchmark chat line " + tick));
		}
	}

	private void particles() {
		ParticleType[] kinds = {ParticleType.FIRE, ParticleType.SMOKE_LARGE, ParticleType.CRIT, ParticleType.CLOUD, ParticleType.BLOCK_DUST};
		int stone = Block.getByBlockState(Blocks.STONE.getDefaultState());
		for (int i = 0; i < PARTICLES_PER_TICK; i++) {
			ParticleType kind = kinds[i % kinds.length];
			int[] args = kind == ParticleType.BLOCK_DUST ? new int[]{stone} : new int[0];
			client().world.addParticle(kind, true, random.nextDouble() * 40 - 20, LegacyWorld.PLATFORM_Y + 1 + random.nextDouble() * 7,
					LegacyWorld.EMPTY_Z - LegacyWorld.HALF + 8 + random.nextDouble() * 40,
					(random.nextDouble() - 0.5) * 0.1, random.nextDouble() * 0.08, (random.nextDouble() - 0.5) * 0.1, args);
		}
	}

	/** Runs after every frame. */
	void frame() {
		Named current = steps.peek();
		if (current == null) return;
		long now = System.nanoTime();
		if (stepStart == 0) stepStart = now;
		double seconds = (now - stepStart) / 1e9;
		try {
			if (current.step().frame(seconds)) {
				steps.remove(current);
				stepStart = 0;
			} else if (seconds > current.timeout()) {
				throw new IllegalStateException("Step " + current.name() + " did not finish in " + current.timeout() + " s");
			}
		} catch (RuntimeException e) {
			e.printStackTrace();
			result.addProperty("error", current.name() + ": " + e);
			steps.clear();
			finish();
		}
	}

	private void measure() {
		if (config.scenes().contains("reload")) {
			JsonArray reloads = new JsonArray();
			result.add("reload_ms", reloads);
			for (int i = 0; i < RELOADS; i++) addReload(reloads);
		}
		if (config.scenes().contains("textcheck")) addTextCheck();
		if (config.scenes().contains("menu")) {
			add("menu settle", STEP_TIMEOUT, s -> s >= TITLE_SETTLE);
			if (config.screenshots()) addScreenshot("menu");
			addRecording("menu", 0, MENU_MEASURE);
			once("lift menu cap", () -> LegacyRecorder.menuUncapped = true);
			add("menu settle", STEP_TIMEOUT, s -> s >= TITLE_SETTLE);
			addRecording("menufree", 0, MENU_MEASURE);
			once("restore menu cap", () -> LegacyRecorder.menuUncapped = false);
		}
		if (config.scenes().stream().allMatch(LegacyRun::outsideWorld)) return;
		openWorld();
		boolean warm = false;
		for (int distance : config.renderDistances()) {
			once("render distance " + distance, () -> client().options.viewDistance = distance);
			for (String id : config.scenes()) {
				if (outsideWorld(id)) continue;
				addScene(id, distance, warm ? config.settle() : config.warmup());
				warm = true;
			}
		}
	}

	private static boolean outsideWorld(String id) {
		return id.equals("menu") || id.equals("reload") || id.equals("startup") || id.equals("textcheck");
	}

	/** Snowball's recorded text against the game's own drawing of the same lines; see {@link LegacyTextCheck}. */
	private void addTextCheck() {
		JsonObject check = new JsonObject();
		result.add("text_check", check);
		int[] frames = {0};
		add("text check warm-up", STEP_TIMEOUT, s -> {
			if (!FabricLoader.getInstance().isModLoaded("snowballclient") || !LegacyTextCheck.applies()) {
				check.addProperty("skipped", "Snowball's text-layout is not on");
				return true;
			}
			LegacyTextCheck.warm();
			return ++frames[0] >= LegacyTextCheck.WARM_FRAMES;
		});
		once("text check", () -> {
			if (!check.has("skipped")) LegacyTextCheck.compare(check, config.out());
		});
	}

	/** A resource reload as F3+T starts it; on 1.8.9 it finishes before the call returns. */
	private void addReload(JsonArray reloads) {
		add("reload settle", STEP_TIMEOUT, s -> s >= 1);
		once("reload", () -> {
			long start = System.nanoTime();
			client().reloadResources();
			reloads.add(new JsonPrimitive((System.nanoTime() - start) / 1_000_000));
		});
	}

	private void openWorld() {
		once("open world", () -> LegacyWorld.open(client()));
		add("world", STEP_TIMEOUT, s -> client().world != null && client().player != null && client().currentScreen == null);
		once("freeze", () -> LegacyWorld.freeze(client()));
	}

	private static void camera(String id, double seconds) {
		switch (id) {
			case "terrain" -> LegacyWorld.place(client(), 100.5, 150, 0.5, seconds * VISTA_TURNS * 360, 14);
			case "entities" -> platformView(LegacyWorld.CROWD_Z);
			case "blockentities" -> platformView(LegacyWorld.SIGNS_Z);
			case "particles", "hud", "inventory" -> platformView(LegacyWorld.EMPTY_Z);
			default -> throw new IllegalArgumentException("Minecraft 1.8.9 has no benchmark scene called " + id);
		}
	}

	private static void platformView(int z) {
		LegacyWorld.place(client(), 0.5, LegacyWorld.PLATFORM_Y + 11, z - LegacyWorld.HALF + 0.5, 0, 24);
	}

	private void addScene(String id, int distance, double settle) {
		boolean hud = id.equals("hud") || id.equals("inventory");
		boolean snowball = FabricLoader.getInstance().isModLoaded("snowballclient");
		once("enter " + id, () -> {
			scene = id;
			sceneTick = 0;
			if (hud) LegacyWorld.run(client(), LegacyWorld.HUD_ON);
			if (hud && snowball) SnowballModules.enableHud();
			if (id.equals("inventory")) client().setScreen(new SurvivalInventoryScreen(client().player));
		});
		add("settle " + id, settle * 2 + STEP_TIMEOUT, s -> {
			camera(id, 0);
			return s >= settle;
		});
		if (config.screenshots()) addScreenshot(distance + "_" + id);
		addRecording(id, distance, config.measure());
		once("leave " + id, () -> {
			scene = null;
			if (id.equals("particles")) client().particleManager.setWorld(client().world);
			if (id.equals("inventory")) client().setScreen(null);
			if (hud && snowball) SnowballModules.restoreHud();
			if (hud) LegacyWorld.run(client(), LegacyWorld.HUD_OFF);
			if (hud) client().inGameHud.getChatHud().clear();
		});
	}

	private void addScreenshot(String name) {
		once("screenshot", () -> {
			try {
				// Minecraft only creates the last folder of the path itself.
				Files.createDirectories(config.out());
			} catch (IOException e) {
				throw new UncheckedIOException(e);
			}
			ScreenshotUtils.saveScreenshot(config.out().toFile(), name + ".png", client().width, client().height, client().getFramebuffer());
		});
	}

	private void addRecording(String id, int distance, double duration) {
		JsonObject entry = new JsonObject();
		String name = distance == 0 ? id : "rd" + distance + "_" + id;
		long[] gcBefore = new long[2];
		add("measure " + name, duration * 4 + 60, s -> {
			if (s == 0) {
				gc(gcBefore);
				unfocusedFrames = 0;
				entry.addProperty("start_ms", System.currentTimeMillis());
				LegacyRecorder.start();
			}
			if (!Display.isActive()) unfocusedFrames++;
			if (distance != 0) camera(id, s);
			return s >= duration;
		});
		once("stop " + name, () -> {
			LegacyRecorder.stop();
			entry.addProperty("end_ms", System.currentTimeMillis());
			long[] gcAfter = new long[2];
			gc(gcAfter);
			entry.addProperty("scene", id);
			entry.addProperty("render_distance", distance);
			entry.addProperty("frames", LegacyRecorder.frames());
			entry.addProperty("seconds", LegacyRecorder.seconds());
			entry.addProperty("gc_count", gcAfter[0] - gcBefore[0]);
			entry.addProperty("gc_ms", gcAfter[1] - gcBefore[1]);
			entry.addProperty("unfocused_frames", unfocusedFrames);
			entry.addProperty("throttled_frames", 0);
			entry.addProperty("width", client().width);
			entry.addProperty("height", client().height);
			entry.addProperty("particles", client().particleManager.getDebugString());
			if (client().world != null) {
				entry.addProperty("chunks", client().worldRenderer.getChunksDebugString());
				entry.addProperty("entities", client().worldRenderer.getEntitiesDebugString());
			}
		});
		add("save " + name, STEP_TIMEOUT, s -> {
			if (s < 0.25) return false;
			LegacyRecorder.drain();
			try {
				LegacyRecorder.write(config.out().resolve(name + ".csv"));
			} catch (IOException e) {
				throw new UncheckedIOException(e);
			}
			sceneResults.add(entry);
			return true;
		});
	}

	private static void gc(long[] into) {
		long count = 0;
		long millis = 0;
		for (GarbageCollectorMXBean bean : ManagementFactory.getGarbageCollectorMXBeans()) {
			count += Math.max(0, bean.getCollectionCount());
			millis += Math.max(0, bean.getCollectionTime());
		}
		into[0] = count;
		into[1] = millis;
	}

	/** Generates everything the scenes can see at 16 chunks, and builds the platforms. */
	private void prepare() {
		openWorld();
		once("render distance", () -> client().options.viewDistance = 16);
		for (int z : new int[]{LegacyWorld.CROWD_Z, LegacyWorld.SIGNS_Z, LegacyWorld.EMPTY_Z}) {
			add("generate " + z, STEP_TIMEOUT, s -> {
				platformView(z);
				return s > 60;
			});
			once("platform " + z, () -> {
				LegacyWorld.platform(client(), z);
				if (z == LegacyWorld.CROWD_Z) LegacyWorld.crowd(client());
				if (z == LegacyWorld.SIGNS_Z) LegacyWorld.signField(client());
			});
			add("build " + z, STEP_TIMEOUT, s -> {
				platformView(z);
				return s > 10;
			});
			addScreenshot("prepare_" + z);
		}
		add("generate vista", STEP_TIMEOUT, s -> {
			camera("terrain", s);
			return s > 60;
		});
	}

	private void finish() {
		result.addProperty("backend", "OpenGL");
		result.addProperty("gpu", GL11.glGetString(GL11.GL_RENDERER));
		result.addProperty("driver", GL11.glGetString(GL11.GL_VERSION));
		result.addProperty("java", System.getProperty("java.vm.name") + " " + System.getProperty("java.vm.version"));
		result.addProperty("jvm_args", String.join(" ", ManagementFactory.getRuntimeMXBean().getInputArguments()));
		result.addProperty("max_heap_mb", Runtime.getRuntime().maxMemory() >> 20);
		JsonObject mods = new JsonObject();
		FabricLoader.getInstance().getAllMods().stream().filter(mod -> mod.getContainingMod().isEmpty())
				.forEach(mod -> mods.add(mod.getMetadata().getId(), new JsonPrimitive(mod.getMetadata().getVersion().getFriendlyString())));
		result.add("mods", mods);
		result.add("scenes", sceneResults);
		try {
			Files.createDirectories(config.out());
			Files.write(config.out().resolve("run.json"), GSON.toJson(result).getBytes(StandardCharsets.UTF_8));
		} catch (IOException e) {
			throw new UncheckedIOException(e);
		}
		client().scheduleStop();
	}
}
