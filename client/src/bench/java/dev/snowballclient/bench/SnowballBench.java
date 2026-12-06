package dev.snowballclient.bench;

import dev.snowballclient.client.SnowballClient;
import dev.snowballclient.client.module.ModuleRegistry;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.InactivityFpsLimit;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Options;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.gui.screens.worldselection.CreateWorldScreen;
import net.minecraft.client.gui.screens.worldselection.WorldCreationUiState;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.io.Writer;
import java.lang.management.ManagementFactory;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.Locale;
import java.util.stream.Collectors;

/**
 * The FPS benchmark (docs/perf/README.md). A development-only mod: it does nothing unless the game is
 * started with {@code -Dsnowball.bench=<name>}, and it is never in the jar players get.
 *
 * <p>It opens the same world every time (created once, from a fixed seed), puts the player in
 * spectator mode at noon with clear weather, applies the settings under test, then flies a fixed
 * circle over the spawn: {@code snowball.bench.warmup} seconds (60) to let chunks, shaders and the JIT
 * settle, then {@code snowball.bench.capture} seconds (120) with every frame's time recorded, and
 * the heap once a second. It writes {@code frames-<time>.csv} and {@code run-<time>.json} to
 * {@code snowball.bench.out} and closes the game.
 *
 * <p>Settings under test, comma separated in {@code snowball.bench.setup}: {@code boost=off|max_fps|
 * balanced|quality}, {@code culling=on|off}, {@code glass=full|lite|off} (menus and HUD),
 * {@code sky=on|off} (Custom Sky), {@code hud=on|off} (every Snowball HUD element).
 */
public final class SnowballBench implements ClientModInitializer {
	private static final Logger LOG = LoggerFactory.getLogger("SnowballBench");
	static final String WORLD = "snowball-bench";
	/** The website's scene seed: a village, trees and water near the spawn. */
	static final String SEED = "snowball";
	private static final int RADIUS = 64;
	private static final int HEIGHT = 30;
	private static final double SECONDS_PER_TURN = 40;
	private static final int MAX_FRAMES = 2_000_000;
	private static final int ENTER = 257;
	/** Longest the game may take to reach the world before the run gives up, instead of waiting forever. */
	private static final long ENTER_LIMIT_NS = 5L * 60 * 1_000_000_000L;
	/** Snowball's own defaults for everything a run can change. */
	static final String DEFAULTS = "boost=off,culling=on,glass=full,sky=off,hud=on";

	private enum Stage { TITLE, ENTERING, SETTLING, WARMUP, CAPTURE, DONE }

	private String name;
	private Path out;
	private long warmupNs;
	private long captureNs;
	private String setup;
	private Stage stage = Stage.TITLE;
	private int settleTicks;
	private double centreX;
	private double centreY;
	private double centreZ;
	private long stageStart;
	private long lastFrame;
	private long lastHeapSample;
	private final long[] frameNs = new long[MAX_FRAMES];
	private final long[] heapBytes = new long[MAX_FRAMES];
	private int frames;
	/** Captured frames drawn while the game's window was not the one in front. */
	private int unfocusedFrames;
	private boolean created;
	private final long started = System.nanoTime();

	@Override
	public void onInitializeClient() {
		name = System.getProperty("snowball.bench");
		if (name == null || name.isBlank()) return;
		out = Path.of(System.getProperty("snowball.bench.out", FabricLoader.getInstance().getGameDir().resolve("bench").toString())).resolve(name);
		warmupNs = (long) (Double.parseDouble(System.getProperty("snowball.bench.warmup", "60")) * 1e9);
		captureNs = (long) (Double.parseDouble(System.getProperty("snowball.bench.capture", "120")) * 1e9);
		setup = System.getProperty("snowball.bench.setup", "");
		LOG.info("Benchmark '{}': warm-up {} s, capture {} s, setup '{}', results in {}", name, warmupNs / 1e9, captureNs / 1e9, setup, out);
		ClientTickEvents.END_CLIENT_TICK.register(this::tick);
		HudElementRegistry.addLast(Identifier.fromNamespaceAndPath("snowballclient-bench", "frame"), (graphics, delta) -> frame());
	}

	// ---- once a tick: get into the world and set it up ----

	private void tick(Minecraft mc) {
		boolean outside = stage == Stage.TITLE || stage == Stage.ENTERING || stage == Stage.SETTLING;
		if (outside && System.nanoTime() - started > ENTER_LIMIT_NS) {
			// A world the game cannot open (one saved by a newer Minecraft, say) leaves it on an error
			// screen. The run fails, and the next one starts, instead of the game waiting there.
			LOG.error("Benchmark: not in the world after {} s, stopping (stage {}, screen {})", ENTER_LIMIT_NS / 1_000_000_000L, stage,
					mc.gui.screen() == null ? "none" : mc.gui.screen().getClass().getSimpleName());
			stage = Stage.DONE;
			mc.stop();
			return;
		}
		switch (stage) {
			case TITLE -> {
				//? if >=26.1 {
				if (mc.gui.overlay() != null || !atTitle(mc)) return;
				//?} else {
				/*if (mc.getOverlay() != null || !atTitle(mc)) return;
				*///?}
				if (mc.getLevelSource().levelExists(WORLD)) {
					LOG.info("Benchmark: opening the world '{}'", WORLD);
					mc.createWorldOpenFlows().openWorld(WORLD, () -> mc.gui.setScreen(new TitleScreen()));
				} else {
					LOG.info("Benchmark: creating the world '{}' from seed '{}'", WORLD, SEED);
					create(mc);
				}
				stage = Stage.ENTERING;
			}
			case ENTERING -> {
				if (mc.level == null || mc.player == null) return;
				settleTicks = 0;
				stage = Stage.SETTLING;
			}
			case SETTLING -> {
				// Two seconds in the world before anything is changed: the spawn's chunks arrive.
				if (++settleTicks < 40) return;
				applySetup(mc);
				LocalPlayer p = mc.player;
				centreX = p.getX();
				centreY = p.getY() + HEIGHT;
				centreZ = p.getZ();
				stageStart = System.nanoTime();
				lastFrame = 0;
				stage = Stage.WARMUP;
				LOG.info("Benchmark: warming up");
			}
			case WARMUP, CAPTURE, DONE -> {
			}
		}
	}

	private static boolean atTitle(Minecraft mc) {
		if (mc.gui.screen() instanceof TitleScreen) return true;
		// Snowball's own main menu is a view on its own screen.
		return mc.gui.screen() != null && mc.gui.screen().getClass().getSimpleName().equals("ViewScreen") && mc.level == null;
	}

	/** The create-world screen with the fixed seed, as a player would fill it in, then its Create button. */
	private void create(Minecraft mc) {
		CreateWorldScreen.openFresh(mc, () -> mc.gui.setScreen(new TitleScreen()));
		if (!(mc.gui.screen() instanceof CreateWorldScreen screen)) throw new IllegalStateException("The create-world screen did not open");
		WorldCreationUiState ui = screen.getUiState();
		ui.setName(WORLD);
		ui.setSeed(SEED);
		ui.setAllowCommands(true);
		ui.setGameMode(WorldCreationUiState.SelectedGameMode.CREATIVE);
		Component create = Component.translatable("selectWorld.create");
		for (var child : screen.children()) {
			if (child instanceof Button button && button.getMessage().equals(create)) {
				button.onPress(new KeyEvent(ENTER, 0, 0));
				created = true;
				return;
			}
		}
		throw new IllegalStateException("No Create button on the create-world screen");
	}

	/** The same view settings on every run, then the settings under test. */
	private void applySetup(Minecraft mc) {
		Options o = mc.options;
		o.renderDistance().set(12);
		o.simulationDistance().set(8);
		o.enableVsync().set(false);
		o.framerateLimit().set(260);
		o.guiScale().set(2);
		o.fov().set(70);
		// Nobody touches the game for three minutes: vanilla would drop to 30 FPS after one ("AFK").
		o.inactivityFpsLimit().set(InactivityFpsLimit.MINIMIZED);
		// Nor may Snowball's own limit for an unfocused window cap it: that measures the cap, not the game.
		SnowballClient.get().modules().get("inactive_fps").ifPresent(m -> m.setEnabled(false));
		var connection = mc.player.connection;
		connection.sendCommand("gamemode spectator");
		connection.sendCommand("time set noon");
		connection.sendCommand("weather clear 1000000");
		// The rule's name changed in 26.1; the one this version does not know is refused in chat.
		connection.sendCommand("gamerule doDaylightCycle false");
		connection.sendCommand("gamerule advance_time false");
		// The run folder keeps its settings between runs, so every setting under test starts from
		// Snowball's defaults; the run's own setup then changes some of them.
		for (String item : (DEFAULTS + "," + setup).split(",")) {
			String[] kv = item.trim().split("=", 2);
			if (kv.length != 2) continue;
			String value = kv[1].trim().toLowerCase(Locale.ROOT);
			boolean on = value.equals("on");
			switch (kv[0].trim()) {
				case "boost" -> ModuleRegistry.FPS_BOOST.choose(value);
				case "culling" -> ModuleRegistry.CULLING.setEnabled(on);
				case "sky" -> ModuleRegistry.CUSTOM_SKY.setEnabled(on);
				case "hud" -> ModuleRegistry.CLIENT_HUD.setEnabled(on);
				case "glass" -> {
					SnowballClient.get().theme().glassQuality = value;
					SnowballClient.get().theme().hudGlass = value;
				}
				default -> LOG.warn("Benchmark: unknown setting '{}'", item);
			}
		}
	}

	// ---- once a frame: fly the circle and record ----

	private void frame() {
		if (stage != Stage.WARMUP && stage != Stage.CAPTURE) return;
		Minecraft mc = Minecraft.getInstance();
		long now = System.nanoTime();
		fly(mc, (now - stageStart) / 1e9 + (stage == Stage.CAPTURE ? warmupNs / 1e9 : 0));
		if (stage == Stage.WARMUP) {
			if (now - stageStart >= warmupNs) {
				stage = Stage.CAPTURE;
				stageStart = now;
				lastFrame = now;
				lastHeapSample = 0;
				frames = 0;
				unfocusedFrames = 0;
				LOG.info("Benchmark: capturing");
			}
			return;
		}
		if (frames < MAX_FRAMES) {
			frameNs[frames] = now - lastFrame;
			long heap = 0;
			if (now - lastHeapSample >= 1_000_000_000L) {
				Runtime r = Runtime.getRuntime();
				heap = r.totalMemory() - r.freeMemory();
				lastHeapSample = now;
			}
			heapBytes[frames] = heap;
			frames++;
			// Windows runs a window that isn't in front more slowly: a run with such frames was not
			// the game alone, and the summary marks it.
			if (!mc.isWindowActive()) unfocusedFrames++;
		}
		lastFrame = now;
		if (now - stageStart >= captureNs) finish(mc);
	}

	private void fly(Minecraft mc, double seconds) {
		LocalPlayer p = mc.player;
		if (p == null) return;
		double angle = seconds / SECONDS_PER_TURN * Math.PI * 2;
		double x = centreX + Math.cos(angle) * RADIUS;
		double z = centreZ + Math.sin(angle) * RADIUS;
		// Looking at the circle's centre, a little down.
		float yaw = (float) Math.toDegrees(Math.atan2(centreZ - z, centreX - x)) - 90f;
		p.absSnapTo(x, centreY, z, yaw, 25f);
	}

	private void finish(Minecraft mc) {
		stage = Stage.DONE;
		String stamp = DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss").withZone(ZoneOffset.UTC).format(Instant.now());
		try {
			Files.createDirectories(out);
			// The first frame's time spans the switch from warm-up; it is left out.
			try (Writer w = Files.newBufferedWriter(out.resolve("frames-" + stamp + ".csv"), StandardCharsets.UTF_8)) {
				for (int i = 1; i < frames; i++) w.write(frameNs[i] + "," + heapBytes[i] + "\n");
			}
			String mods = FabricLoader.getInstance().getAllMods().stream()
					.map(m -> m.getMetadata().getId() + " " + m.getMetadata().getVersion().getFriendlyString())
					.filter(s -> !s.startsWith("java ") && !s.startsWith("fabric-") || s.startsWith("fabric-api "))
					.sorted().collect(Collectors.joining("\", \"", "[\"", "\"]"));
			String meta = "{\n"
					+ "  \"name\": \"" + name + "\",\n"
					+ "  \"minecraft\": \"" + FabricLoader.getInstance().getModContainer("minecraft").map(m -> m.getMetadata().getVersion().getFriendlyString()).orElse("?") + "\",\n"
					+ "  \"setup\": \"" + setup + "\",\n"
					+ "  \"worldCreatedThisRun\": " + created + ",\n"
					+ "  \"warmupSeconds\": " + warmupNs / 1e9 + ",\n"
					+ "  \"captureSeconds\": " + captureNs / 1e9 + ",\n"
					+ "  \"frames\": " + (frames - 1) + ",\n"
					+ "  \"unfocusedFrames\": " + unfocusedFrames + ",\n"
					+ "  \"window\": \"" + mc.getWindow().getWidth() + "x" + mc.getWindow().getHeight() + "\",\n"
					+ "  \"maxHeapMb\": " + Runtime.getRuntime().maxMemory() / 1048576 + ",\n"
					+ "  \"jvm\": \"" + System.getProperty("java.vm.name") + " " + System.getProperty("java.version") + "\",\n"
					// Only the memory and JVM flags: the -D properties hold local paths and the locale.
					+ "  \"jvmArgs\": \"" + ManagementFactory.getRuntimeMXBean().getInputArguments().stream().filter(a -> a.startsWith("-X")).collect(Collectors.joining(" ")) + "\",\n"
					+ "  \"mods\": " + mods + "\n"
					+ "}\n";
			Files.writeString(out.resolve("run-" + stamp + ".json"), meta, StandardCharsets.UTF_8);
			LOG.info("Benchmark: {} frames written to {}", frames - 1, out);
		} catch (IOException e) {
			throw new UncheckedIOException("Could not write the benchmark's results to " + out, e);
		}
		mc.stop();
	}
}
