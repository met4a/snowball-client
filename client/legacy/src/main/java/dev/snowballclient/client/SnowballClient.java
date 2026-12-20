package dev.snowballclient.client;

import dev.snowballclient.client.config.ConfigManager;
import dev.snowballclient.client.gui.CrashView;
import dev.snowballclient.client.gui.RadialMenuView;
import dev.snowballclient.client.gui.radial.RadialLayout;
import dev.snowballclient.client.gui.radial.RadialMetrics;
import dev.snowballclient.client.gui.radial.WheelTextures;
import dev.snowballclient.client.gui.theme.Theme;
import dev.snowballclient.client.gui.title.RecentServers;
import dev.snowballclient.client.gui.title.TitleArt;
import dev.snowballclient.client.hud.HudRenderer;
import dev.snowballclient.client.keybind.KeybindTracker;
import dev.snowballclient.client.module.ModuleManager;
import dev.snowballclient.client.module.ModuleCategory;
import dev.snowballclient.client.module.ModuleRegistry;
import dev.snowballclient.client.skins.SkinHooks;
import dev.snowballclient.client.social.Rank;
import dev.snowballclient.client.social.SnowballPlayers;
import dev.snowballclient.client.social.SnowballPresence;
import dev.snowballclient.client.perf.ClientTicks;
import dev.snowballclient.client.perf.ModRequests;
import dev.snowballclient.client.perf.ModScanner;
import dev.snowballclient.client.perf.Optimization;
import dev.snowballclient.client.platform.LegacyCanvas;
import dev.snowballclient.client.platform.LegacyKeys;
import dev.snowballclient.client.platform.LegacyMenuCheck;
import dev.snowballclient.client.platform.LegacyScreen;
import dev.snowballclient.client.platform.LegacyTextures;
import dev.snowballclient.client.util.OptionsSaver;
import dev.snowballclient.client.waypoint.WaypointStore;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.loader.api.FabricLoader;
import net.legacyfabric.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.legacyfabric.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.legacyfabric.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.legacyfabric.fabric.api.client.rendering.v1.HudRenderCallback;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ServerInfo;
import net.minecraft.client.option.KeyBinding;
import dev.snowballclient.client.spotify.NowPlaying;
import dev.snowballclient.client.util.StartupTimer;
import net.minecraft.client.util.ScreenshotUtils;
import net.minecraft.client.util.Window;
import net.minecraft.text.LiteralText;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.lwjgl.input.Keyboard;

import java.nio.file.Path;

/** Snowball Client on Minecraft 1.8.9: the same menus and settings as the newer versions. */
public final class SnowballClient implements ClientModInitializer {
	public static final String MOD_ID = "snowballclient";
	public static final Logger LOGGER = LogManager.getLogger("SnowballClient");
	private static final int AUTOSAVE_TICKS = 100;
	private static final int TEXTURE_WARMUP_TICKS = 20;

	private static SnowballClient instance;

	private final ModuleManager modules = new ModuleManager();
	private final Theme theme = new Theme();
	private final WaypointStore waypoints = new WaypointStore();
	private final WheelTextures wheelTextures = new WheelTextures();
	private final RadialLayout radialLayout = RadialLayout.forSegments(ModuleCategory.values().length);
	private final LegacyCanvas hudCanvas = new LegacyCanvas();
	private ConfigManager config;
	private ModRequests modRequests;
	private RecentServers recentServers;
	private KeybindTracker keybinds;
	private KeyBinding openMenuKey;
	private KeyBinding spotifyPlayPause;
	private KeyBinding spotifyNext;
	private KeyBinding spotifyPrevious;
	private HudRenderer hud;
	private int autosaveCountdown = AUTOSAVE_TICKS;
	private int warmupCountdown = 1;
	/** -Dsnowball.autocheck=<ticks>: read once, because this is checked on every client tick. */
	private final int checkAt = Integer.getInteger("snowball.autocheck", -1);
	private int checkTicks;
	private LegacyMenuCheck menuCheck;
	private boolean wasInWorld;
	private String savedClientSettings = "";

	public static SnowballClient get() {
		return instance;
	}

	public ModuleManager modules() {
		return modules;
	}

	public Theme theme() {
		return theme;
	}

	public WaypointStore waypoints() {
		return waypoints;
	}

	public ConfigManager config() {
		return config;
	}

	public ModRequests modRequests() {
		return modRequests;
	}

	public RecentServers recentServers() {
		return recentServers;
	}

	public WheelTextures wheelTextures() {
		return wheelTextures;
	}

	public RadialLayout radialLayout() {
		return radialLayout;
	}

	public KeyBinding openMenuKey() {
		return openMenuKey;
	}

	public Path gameDirectory() {
		return FabricLoader.getInstance().getGameDir();
	}

	/** This build's version, as written in fabric.mod.json. */
	public String version() {
		return FabricLoader.getInstance().getModContainer(MOD_ID)
				.map(mod -> mod.getMetadata().getVersion().getFriendlyString())
				.orElse("");
	}

	@Override
	public void onInitializeClient() {
		StartupTimer.initStarted();
		instance = this;
		FabricLoader loader = FabricLoader.getInstance();
		Path configDir = loader.getConfigDir().resolve(MOD_ID);
		config = new ConfigManager(configDir);
		modRequests = new ModRequests(configDir.resolve("mod-requests.json"));
		modRequests.load();
		recentServers = new RecentServers(configDir.resolve("recent-servers.json"));
		recentServers.load();

		ModuleRegistry.registerAll(modules, waypoints, theme, config.clientSettings(), modRequests,
				loader::isModLoaded, ModScanner.disabledMods(loader.getGameDir().resolve("mods")));
		config.loadAll(modules, theme, waypoints);
		ModuleRegistry.INTERFACE.pullFromTheme(config.clientSettings());
		// Menus cannot stand in the world on this version: 3D Menus only leans, so its window settings are not shown.
		ModuleRegistry.MENU_3D.style.hide();
		ModuleRegistry.MENU_3D.distance.hide();
		ModuleRegistry.MENU_3D.size.hide();
		modules.clearDirty();
		savedClientSettings = config.clientSettings().toJson().toString();
		keybinds = new KeybindTracker(modules);
		hud = new HudRenderer(modules, theme);

		openMenuKey = KeyBindingHelper.registerKeyBinding(new KeyBinding("key.snowballclient.open_menu", Keyboard.KEY_RSHIFT, "key.category.snowballclient.main"));
		// Unbound until the player picks keys under Controls.
		spotifyPlayPause = KeyBindingHelper.registerKeyBinding(new KeyBinding("key.snowballclient.spotify_play_pause", Keyboard.KEY_NONE, "key.category.snowballclient.main"));
		spotifyNext = KeyBindingHelper.registerKeyBinding(new KeyBinding("key.snowballclient.spotify_next", Keyboard.KEY_NONE, "key.category.snowballclient.main"));
		spotifyPrevious = KeyBindingHelper.registerKeyBinding(new KeyBinding("key.snowballclient.spotify_previous", Keyboard.KEY_NONE, "key.category.snowballclient.main"));
		NowPlaying.start();
		ClientLifecycleEvents.CLIENT_STOPPING.register(client -> NowPlaying.get().stop());
		modules.onKeybindChanged(m -> config.saveKeybinds(modules));
		modules.onStateChanged(m -> {
			// Only keybind toggles (no screen open) produce notifications; menu clicks are already visible.
			MinecraftClient client = MinecraftClient.getInstance();
			if (client != null && client.currentScreen == null && ModuleRegistry.NOTIFICATIONS != null) {
				ModuleRegistry.NOTIFICATIONS.onModuleToggled(m);
			}
		});

		HudRenderCallback.EVENT.register((client, tickDelta) -> hud.render(hudCanvas.frame()));
		ClientTickEvents.START_CLIENT_TICK.register(client -> ClientTicks.next());
		ClientTickEvents.END_CLIENT_TICK.register(this::onEndTick);
		ClientLifecycleEvents.CLIENT_STOPPING.register(client -> saveAll());
		// Other Snowball players see this player's badge only while this game runs Snowball Client.
		SnowballPresence.start(SnowballClient::presenceAccount, () -> ModuleRegistry.INTERFACE == null || ModuleRegistry.INTERFACE.showMe.isOn());
		ClientLifecycleEvents.CLIENT_STOPPING.register(client -> SnowballPresence.stop());
		// The skin changer wears skins through Mojang with this account. 1.8.9 keeps the skin it
		// loaded until you rejoin, so SkinHooks.platform stays as it is.
		SkinHooks.account = SnowballClient::presenceAccount;
		// The launcher passes the rank the backend granted this account; the client only reads it.
		SnowballPlayers.setSelfRank(Rank.byId(System.getProperty("snowball.rank", "snowball")));
		LOGGER.info("Snowball Client initialised with {} modules", modules.all().size());
		LOGGER.info(Optimization.summary());
		StartupTimer.initFinished();
	}

	/** The signed-in account, as 1.8.9 keeps it: the id comes without dashes. */
	private static SnowballPresence.Account presenceAccount() {
		var session = MinecraftClient.getInstance().getSession();
		if (session == null || session.getUuid() == null) return null;
		String hex = session.getUuid().replace("-", "");
		if (!hex.matches("[0-9a-fA-F]{32}")) return null;
		java.util.UUID id = new java.util.UUID(Long.parseUnsignedLong(hex.substring(0, 16), 16), Long.parseUnsignedLong(hex.substring(16), 16));
		return new SnowballPresence.Account(session.getUsername(), id, session.getAccessToken());
	}

	private void onEndTick(MinecraftClient client) {
		// 1.8.9 loads before its first screen, so the first title screen is the game being ready.
		if (!StartupTimer.reported() && (client.currentScreen instanceof net.minecraft.client.gui.screen.TitleScreen
				|| (client.currentScreen instanceof LegacyScreen screen && screen.view() instanceof dev.snowballclient.client.gui.TitleMenuView))) {
			LOGGER.info(StartupTimer.titleLine());
		}
		while (openMenuKey.wasPressed()) {
			if (client.currentScreen == null && client.player != null) LegacyScreen.show(new RadialMenuView(this));
		}
		while (spotifyPlayPause.wasPressed()) NowPlaying.get().control(NowPlaying.Action.PLAY_PAUSE);
		while (spotifyNext.wasPressed()) NowPlaying.get().control(NowPlaying.Action.NEXT);
		while (spotifyPrevious.wasPressed()) NowPlaying.get().control(NowPlaying.Action.PREVIOUS);
		if (client.currentScreen == null && client.player != null && client.focused) {
			keybinds.tick(key -> Keyboard.isKeyDown(LegacyKeys.toLwjgl(key)), true);
		} else {
			keybinds.releaseAll();
		}
		modules.tick();
		OptionsSaver.tick(client);
		runAutomatedCheck(client);

		// Build the wheel textures for the current window size in the background before the menu opens.
		if (--warmupCountdown <= 0) {
			warmupCountdown = TEXTURE_WARMUP_TICKS;
			Window window = new Window(client);
			RadialMetrics metrics = RadialMetrics.compute(window.getWidth(), window.getHeight(), window.getScaleFactor(), theme.scale);
			wheelTextures.update(LegacyTextures.INSTANCE, metrics.texturePixels(), theme, radialLayout);
		}

		boolean inWorld = client.world != null && client.player != null;
		if (inWorld && !wasInWorld) {
			showMenuHint(client);
			TitleArt.release();
			ServerInfo server = client.getCurrentServerEntry();
			if (!client.isIntegratedServerRunning() && server != null && !server.isLocal()) recentServers.joined(server.name, server.address);
		}
		if (!inWorld && wasInWorld) saveIfDirty();
		wasInWorld = inWorld;

		if (--autosaveCountdown <= 0) {
			autosaveCountdown = AUTOSAVE_TICKS;
			saveIfDirty();
		}
	}

	/**
	 * The release check for this version. Minecraft 1.8.9 has no client game test framework, so with
	 * -Dsnowball.autocheck=&lt;ticks&gt; the client opens its menu on its own and saves screenshots of it.
	 */
	private void runAutomatedCheck(MinecraftClient client) {
		if (checkAt < 0) return;
		if (menuCheck != null) {
			if (menuCheck.tick()) menuCheck = null;
			return;
		}
		checkTicks++;
		if (checkTicks == checkAt) {
			screenshot(client, "check_main_menu");
			menuCheck = new LegacyMenuCheck(client, name -> screenshot(client, name));
		}
		else if (checkTicks == checkAt + 20) LegacyScreen.show(new RadialMenuView(this));
		else if (checkTicks == checkAt + 60) screenshot(client, "check_snowball_menu");
		// Anti-Crash: a deliberate error, as a broken mod would throw; the crash screen takes over.
		else if (checkTicks == checkAt + 80) throw new IllegalStateException("Snowball Anti-Crash automated check");
		else if (checkTicks == checkAt + 120) screenshot(client, "check_anti_crash");
		else if (checkTicks == checkAt + 140 && client.currentScreen instanceof LegacyScreen screen && screen.view() instanceof CrashView crash) crash.press("Title screen");
		else if (checkTicks == checkAt + 180) screenshot(client, "check_after_crash");
	}

	private void screenshot(MinecraftClient client, String name) {
		ScreenshotUtils.saveScreenshot(client.runDirectory, name + ".png", client.width, client.height, client.getFramebuffer());
		LOGGER.info("Automated check screenshot saved: {}", name);
	}

	private void showMenuHint(MinecraftClient client) {
		if (!config.clientSettings().showMenuHint) return;
		String key = Keyboard.getKeyName(openMenuKey.getCode());
		client.inGameHud.getChatHud().addMessage(new LiteralText("Press " + key + " to open the Snowball Client menu"));
		config.clientSettings().showMenuHint = false;
	}

	/** Writes only the files whose in-memory state changed. Safe to call often. */
	public void saveIfDirty() {
		if (config == null) return;
		if (modules.isDirty()) config.saveModules(modules);
		if (ModuleRegistry.INTERFACE != null && ModuleRegistry.INTERFACE.consumeThemeDirty()) config.saveTheme(theme);
		if (waypoints.isDirty()) config.saveWaypoints(waypoints);
		String client = config.clientSettings().toJson().toString();
		if (!client.equals(savedClientSettings)) {
			config.saveClientSettings();
			savedClientSettings = client;
		}
	}

	private void saveAll() {
		if (config == null) return;
		config.saveAll(modules, theme, waypoints);
		LOGGER.info("Snowball Client settings saved");
	}
}
