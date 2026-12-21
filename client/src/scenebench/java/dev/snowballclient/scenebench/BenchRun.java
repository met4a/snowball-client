package dev.snowballclient.scenebench;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.mojang.blaze3d.pipeline.RenderTarget;
//? if >=26.2
import com.mojang.blaze3d.systems.DeviceInfo;
import com.mojang.blaze3d.systems.RenderSystem;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.Overlay;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.lang.management.GarbageCollectorMXBean;
import java.lang.management.ManagementFactory;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.concurrent.CompletableFuture;
import java.util.function.Supplier;

/**
 * Drives one benchmark launch from start to exit: a queue of steps, the current one asked after every
 * frame whether it has finished.
 */
final class BenchRun {
	private static final Logger LOG = LoggerFactory.getLogger("SnowballBench");
	private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
	private static final double TITLE_SETTLE = 5;
	private static final double MENU_MEASURE = 10;
	private static final int RELOADS = 5;
	private static final double STEP_TIMEOUT = 240;
	private static final double GENERATE_TIMEOUT = 3600;

	/** Returns true once the step is complete; {@code seconds} counts from when the step began. */
	private interface Step {
		boolean frame(double seconds);
	}

	private record Named(String name, double timeout, Step step) {
	}

	private final Supplier<Minecraft> client;
	private final BenchConfig config;
	private final Deque<Named> steps = new ArrayDeque<>();
	private final JsonObject result = new JsonObject();
	private final JsonArray sceneResults = new JsonArray();
	private long stepStart;
	private Scene scene;
	private int sceneTick;
	private int unfocusedFrames;
	private int throttledFrames;
	private int lastChunks;
	private long stableSince;
	private boolean firstFrame;
	private boolean inStep;
	private boolean titleShown;

	BenchRun(Supplier<Minecraft> client, BenchConfig config) {
		this.client = client;
		this.config = config;
		result.addProperty("jvm_start_ms", ManagementFactory.getRuntimeMXBean().getStartTime());
		add("title", STEP_TIMEOUT, this::waitForTitle);
		if (config.scenes().contains("prepare")) prepare();
		else measure();
		add("finish", STEP_TIMEOUT, s -> {
			finish();
			return true;
		});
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
		Minecraft mc = client.get();
		if (scene != null && mc.level != null) scene.tick(mc, sceneTick++);
	}

	/** Runs after every frame. */
	void frame() {
		if (!firstFrame) {
			firstFrame = true;
			result.addProperty("first_frame_ms", System.currentTimeMillis());
		}
		Named current = steps.peek();
		// 1.21.11 draws loading frames inside world creation, which would start the same step again.
		if (current == null || inStep) return;
		long now = System.nanoTime();
		if (stepStart == 0) stepStart = now;
		double seconds = (now - stepStart) / 1e9;
		inStep = true;
		try {
			if (current.step().frame(seconds)) {
				steps.remove(current);
				stepStart = 0;
			} else if (seconds > current.timeout()) {
				throw new IllegalStateException("Step " + current.name() + " did not finish in " + current.timeout() + " s");
			}
		} catch (RuntimeException e) {
			LOG.error("Benchmark failed in step {}", current.name(), e);
			result.addProperty("error", current.name() + ": " + e);
			steps.clear();
			finish();
		} finally {
			inStep = false;
		}
	}

	private boolean waitForTitle(double seconds) {
		Minecraft mc = client.get();
		if (!mc.isGameLoadFinished() || mc.gui.screen() == null) return false;
		if (!titleShown) {
			titleShown = true;
			result.addProperty("title_behind_overlay_ms", System.currentTimeMillis());
		}
		if (overlay(mc) != null) return false;
		result.addProperty("title_ms", System.currentTimeMillis());
		result.addProperty("title_screen", mc.gui.screen().getClass().getName());
		if (openGl()) result.addProperty("gl_query_ns", GlSync.nanosPerQuery());
		return true;
	}

	private static boolean openGl() {
		//? if >=26.2 {
		return RenderSystem.getDevice().getDeviceInfo().backendName().equals("OpenGL");
		//?} else {
		/*return RenderSystem.getDevice().getBackendName().equals("OpenGL");
		*///?}
	}

	private static Overlay overlay(Minecraft mc) {
		//? if >=26.2 {
		return mc.gui.overlay();
		//?} else {
		/*return mc.getOverlay();
		*///?}
	}

	private void measure() {
		if (config.scenes().contains("reload")) {
			JsonArray reloads = new JsonArray();
			result.add("reload_ms", reloads);
			for (int i = 0; i < RELOADS; i++) addReload(reloads);
		}
		if (config.scenes().contains("menu")) {
			add("menu settle", STEP_TIMEOUT, s -> s >= TITLE_SETTLE);
			if (config.screenshots()) addScreenshot("menu");
			addRecording("menu", 0, MENU_MEASURE);
			once("lift menu cap", () -> FrameRecorder.menuUncapped = true);
			add("menu settle", STEP_TIMEOUT, s -> s >= TITLE_SETTLE);
			addRecording("menufree", 0, MENU_MEASURE);
			once("restore menu cap", () -> FrameRecorder.menuUncapped = false);
		}
		var world = config.scenes().stream().filter(id -> !id.equals("menu") && !id.equals("reload") && !id.equals("startup")).map(Scenes::byId).toList();
		if (world.isEmpty()) return;
		once("open world", () -> {
			client.get().options.renderDistance().set(config.renderDistances().getFirst());
			client.get().createWorldOpenFlows().openWorld(BenchConfig.WORLD, () -> LOG.error("Opening the world was cancelled"));
		});
		addWaitForWorld();
		once("freeze", () -> WorldBuilder.freeze(client.get()));
		boolean warm = false;
		for (int distance : config.renderDistances()) {
			once("render distance " + distance, () -> client.get().options.renderDistance().set(distance));
			for (Scene next : world) {
				addScene(next, distance, warm ? config.settle() : config.warmup());
				warm = true;
			}
		}
	}

	private void addWaitForWorld() {
		add("world", STEP_TIMEOUT, s -> {
			Minecraft mc = client.get();
			if (mc.level == null || mc.player == null || mc.gui.screen() != null || overlay(mc) != null) return false;
			mc.player.getAbilities().flying = true;
			mc.player.onUpdateAbilities();
			return true;
		});
	}

	private void addReload(JsonArray reloads) {
		long[] start = new long[1];
		CompletableFuture<?>[] reload = new CompletableFuture[1];
		add("reload", STEP_TIMEOUT, s -> {
			if (reload[0] == null) {
				if (s < 1) return false;
				start[0] = System.nanoTime();
				reload[0] = client.get().reloadResourcePacks();
				reload[0].thenRun(() -> reloads.add((System.nanoTime() - start[0]) / 1_000_000));
			}
			return reload[0].isDone() && overlay(client.get()) == null;
		});
	}

	private void addScene(Scene next, int distance, double settle) {
		once("enter " + next.id(), () -> {
			scene = next;
			sceneTick = 0;
			lastChunks = -1;
			next.enter(client.get());
		});
		add("settle " + next.id(), Math.max(STEP_TIMEOUT, settle * 2), s -> {
			next.camera(client.get(), 0);
			return settled() && s >= settle;
		});
		if (config.screenshots()) addScreenshot(distance + "_" + next.id());
		addRecording(next.id(), distance, config.measure());
		once("leave " + next.id(), () -> {
			next.leave(client.get());
			scene = null;
		});
	}

	/** Chunks have stopped arriving and nothing is waiting to be built, for two seconds. */
	private boolean settled() {
		Minecraft mc = client.get();
		int chunks = mc.level.getChunkSource().getLoadedChunksCount();
		long now = System.nanoTime();
		if (chunks != lastChunks || !mc.levelRenderer.hasRenderedAllSections()) {
			lastChunks = chunks;
			stableSince = now;
		}
		return now - stableSince > 2_000_000_000L;
	}

	private void addScreenshot(String name) {
		once("screenshot", () -> {
			//? if >=26.2 {
			RenderTarget target = client.get().gameRenderer.mainRenderTarget();
			//?} else {
			/*RenderTarget target = client.get().getMainRenderTarget();
			*///?}
			try {
				// Minecraft only creates the last folder of the path itself.
				Files.createDirectories(config.out());
			} catch (IOException e) {
				throw new UncheckedIOException(e);
			}
			Screenshot.grab(config.out().toFile(), name + ".png", target, 1, message -> LOG.info("{}", message.getString()));
		});
	}

	private void addRecording(String id, int distance, double duration) {
		JsonObject entry = new JsonObject();
		String name = distance == 0 ? id : "rd" + distance + "_" + id;
		long[] gcBefore = new long[2];
		add("measure " + name, duration * 4 + 60, s -> {
			Minecraft mc = client.get();
			if (s == 0) {
				gc(gcBefore);
				unfocusedFrames = 0;
				throttledFrames = 0;
				entry.addProperty("start_ms", System.currentTimeMillis());
				FrameRecorder.start();
			}
			if (!mc.isWindowActive()) unfocusedFrames++;
			if (mc.getFramerateLimitTracker().isHeavilyThrottled()) throttledFrames++;
			if (scene != null) scene.camera(mc, s);
			return s >= duration;
		});
		once("stop " + name, () -> {
			Minecraft mc = client.get();
			FrameRecorder.stop();
			entry.addProperty("end_ms", System.currentTimeMillis());
			long[] gcAfter = new long[2];
			gc(gcAfter);
			entry.addProperty("scene", id);
			entry.addProperty("render_distance", distance);
			entry.addProperty("frames", FrameRecorder.frames());
			entry.addProperty("seconds", FrameRecorder.seconds());
			entry.addProperty("gc_count", gcAfter[0] - gcBefore[0]);
			entry.addProperty("gc_ms", gcAfter[1] - gcBefore[1]);
			entry.addProperty("unfocused_frames", unfocusedFrames);
			entry.addProperty("throttled_frames", throttledFrames);
			entry.addProperty("width", mc.getWindow().getWidth());
			entry.addProperty("height", mc.getWindow().getHeight());
			entry.addProperty("gui_scale", mc.getWindow().getGuiScale());
			entry.addProperty("particles", mc.particleEngine.countParticles());
			if (mc.level != null) {
				entry.addProperty("chunks", mc.level.getChunkSource().getLoadedChunksCount());
				entry.addProperty("entities", mc.level.getEntityCount());
				//? if >=26.2 {
				entry.addProperty("rendered_sections", mc.levelExtractor.countRenderedSections());
				//?} else {
				/*entry.addProperty("rendered_sections", mc.levelRenderer.countRenderedSections());
				*///?}
			}
		});
		// The last frames' GPU timestamps need a few more frames to arrive.
		add("save " + name, STEP_TIMEOUT, s -> {
			if (s < 0.25) return false;
			FrameRecorder.drain();
			try {
				FrameRecorder.write(config.out().resolve(name + ".csv"));
			} catch (IOException e) {
				throw new UncheckedIOException(e);
			}
			sceneResults.add(entry);
			LOG.info("Measured {}: {} frames", name, entry.get("frames"));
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

	private void prepare() {
		once("create world", () -> WorldBuilder.create(client.get()));
		addWaitForWorld();
		once("freeze", () -> WorldBuilder.freeze(client.get()));
		for (int z : new int[]{WorldBuilder.CROWD_Z, WorldBuilder.SIGNS_Z, WorldBuilder.EMPTY_Z}) {
			add("platform " + z, STEP_TIMEOUT, s -> {
				if (s == 0) WorldBuilder.platform(client.get(), z);
				Minecraft mc = client.get();
				mc.player.snapTo(0.5, WorldBuilder.PLATFORM_Y + 11, z + 0.5, 0, 90);
				// Forced chunks load in the background; building again once they have makes a late chunk harmless.
				if (s > 15) WorldBuilder.platform(mc, z);
				return s > 15;
			});
			add("build " + z, STEP_TIMEOUT, s -> {
				if (s == 0 && z == WorldBuilder.CROWD_Z) WorldBuilder.crowd(client.get());
				if (s == 0 && z == WorldBuilder.SIGNS_Z) WorldBuilder.signField(client.get());
				return s > 5;
			});
		}
		once("release", () -> WorldBuilder.releaseForcedChunks(client.get()));
		add("generate", GENERATE_TIMEOUT, s -> {
			if (s == 0) {
				WorldBuilder.startGenerating();
				return false;
			}
			return s > 5 && !WorldBuilder.generating();
		});
		once("park", () -> client.get().player.snapTo(0.5, 150, 0.5, 0, 0));
		add("save world", STEP_TIMEOUT, s -> s > 5);
	}

	private void finish() {
		Minecraft mc = client.get();
		//? if >=26.2 {
		DeviceInfo device = RenderSystem.getDevice().getDeviceInfo();
		result.addProperty("backend", device.backendName());
		result.addProperty("gpu", device.name());
		result.addProperty("driver", device.driverInfo());
		//?} else {
		/*var device = RenderSystem.getDevice();
		result.addProperty("backend", device.getBackendName());
		result.addProperty("gpu", device.getRenderer());
		result.addProperty("driver", device.getVersion());
		*///?}
		result.addProperty("java", System.getProperty("java.vm.name") + " " + System.getProperty("java.vm.version"));
		result.addProperty("jvm_args", String.join(" ", ManagementFactory.getRuntimeMXBean().getInputArguments()));
		result.addProperty("max_heap_mb", Runtime.getRuntime().maxMemory() >> 20);
		JsonObject mods = new JsonObject();
		FabricLoader.getInstance().getAllMods().stream().filter(mod -> mod.getContainingMod().isEmpty())
				.forEach(mod -> mods.addProperty(mod.getMetadata().getId(), mod.getMetadata().getVersion().getFriendlyString()));
		result.add("mods", mods);
		result.add("scenes", sceneResults);
		try {
			Files.createDirectories(config.out());
			Files.writeString(config.out().resolve("run.json"), GSON.toJson(result), StandardCharsets.UTF_8);
		} catch (IOException e) {
			LOG.error("Could not write the benchmark result", e);
		}
		mc.stop();
	}
}
