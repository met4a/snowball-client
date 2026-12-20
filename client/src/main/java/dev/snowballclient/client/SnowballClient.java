package dev.snowballclient.client;

import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.blaze3d.platform.Window;
import dev.snowballclient.client.config.ConfigManager;
import dev.snowballclient.client.gui.RadialMenuView;
import dev.snowballclient.client.gui.radial.RadialLayout;
import dev.snowballclient.client.gui.radial.RadialMetrics;
import dev.snowballclient.client.gui.radial.WheelTextures;
import dev.snowballclient.client.gui.snowglass.GlassLabView;
import dev.snowballclient.client.gui.theme.Theme;
import dev.snowballclient.client.hud.HudRenderer;
import dev.snowballclient.client.keybind.KeybindTracker;
import dev.snowballclient.client.module.ModuleManager;
import dev.snowballclient.client.module.ModuleCategory;
import dev.snowballclient.client.module.ModuleRegistry;
import dev.snowballclient.client.module.fps.ExternalModModule;
import dev.snowballclient.client.module.storage.ClientContainerPreviewTooltip;
import dev.snowballclient.client.module.storage.ContainerPreview;
import dev.snowballclient.client.perf.ClientTicks;
import dev.snowballclient.client.perf.ModRequests;
import dev.snowballclient.client.perf.ModScanner;
import dev.snowballclient.client.perf.Optimization;
import dev.snowballclient.client.module.client.Menu3D;
import dev.snowballclient.client.platform.CrystalEffectsWorld;
import dev.snowballclient.client.platform.HitEffectsWorld;
import dev.snowballclient.client.platform.LyricsWorld;
import dev.snowballclient.client.platform.MinecraftSkinPlatform;
import dev.snowballclient.client.platform.MinecraftTextures;
import dev.snowballclient.client.platform.SnowglassRenderer;
import dev.snowballclient.client.platform.SpatialGame;
import dev.snowballclient.client.platform.ViewScreen;
import dev.snowballclient.client.gui.TitleMenuView;
import dev.snowballclient.client.gui.title.RecentServers;
import dev.snowballclient.client.gui.title.TitleArt;
import dev.snowballclient.client.util.StartupTimer;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.multiplayer.ServerData;
import dev.snowballclient.client.social.Rank;
import dev.snowballclient.client.hud.NotificationCenter;
import dev.snowballclient.client.social.SnowballPlayers;
import dev.snowballclient.client.social.SnowballPresence;
import dev.snowballclient.client.spotify.NowPlaying;
import dev.snowballclient.client.cosmetics.CustomCapes;
import dev.snowballclient.client.emote.Emotes;
import dev.snowballclient.client.emote.SelfSkin;
import dev.snowballclient.client.gui.EmoteWheelView;
import dev.snowballclient.client.social.Looks;
import dev.snowballclient.client.social.SnowballLive;
import dev.snowballclient.client.skins.SkinHooks;
import net.minecraft.client.CameraType;
import dev.snowballclient.client.util.OptionsSaver;
import dev.snowballclient.client.waypoint.WaypointStore;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.rendering.v1.ClientTooltipComponentCallback;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
//? if >=26.1 {
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents;
//?} else {
/*import net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderEvents;
*///?}
import net.fabricmc.fabric.api.event.player.AttackEntityCallback;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.nio.file.Path;

public final class SnowballClient implements ClientModInitializer {
	public static final String MOD_ID = "snowballclient";
	public static final Logger LOGGER = LoggerFactory.getLogger("SnowballClient");
	private static final int DEFAULT_MENU_KEY = 344; // Right Shift
	private static final int AUTOSAVE_TICKS = 100;
	private static final int TEXTURE_WARMUP_TICKS = 20;

	private static SnowballClient instance;

	private final ModuleManager modules = new ModuleManager();
	private final Theme theme = new Theme();
	private final WaypointStore waypoints = new WaypointStore();
	private final WheelTextures wheelTextures = new WheelTextures();
	private final RadialLayout radialLayout = RadialLayout.forSegments(ModuleCategory.values().length);
	private ConfigManager config;
	private ModRequests modRequests;
	private RecentServers recentServers;
	private KeybindTracker keybinds;
	private KeyMapping openMenuKey;
	private KeyMapping spotifyPlayPause;
	private KeyMapping spotifyNext;
	private KeyMapping spotifyPrevious;
	private KeyMapping emoteWheelKey;
	/** Development runs only: opens the Snowglass Lab. */
	private KeyMapping glassLabKey;
	private boolean wasEmoting;
	private double emoteX;
	private double emoteZ;
	private CameraType cameraBeforeEmote;
	private int autosaveCountdown = AUTOSAVE_TICKS;
	private int warmupCountdown = 1;
	private boolean wasInWorld;
	/** The custom cape version staff last approved for you, to tell others as soon as it changes. */
	private int knownCapeVersion;
	private int lastHurtTime;
	private String savedClientSettings = "";

	public static SnowballClient get() {
		return instance;
	}

	/** Whether to draw the Snowball loading screen. Safe before the client has started: the answer is then yes. */
	public static boolean showLoadingScreen() {
		return ModuleRegistry.INTERFACE == null || ModuleRegistry.INTERFACE.customLoadingScreen.isOn();
	}

	/**
	 * How ranks appear in the player list: "badge_tag", "badge", "tag", or "off" for nothing at all.
	 * The mixin reads this rather than deciding for itself, so the shape stays one setting.
	 */
	/** Whether a Snowball badge is drawn on the name above a player's head. */
	private static final java.util.function.Supplier<SnowballPresence.Account> PRESENCE_ACCOUNT = () -> {
		var user = Minecraft.getInstance().getUser();
		return user == null ? null : new SnowballPresence.Account(user.getName(), user.getProfileId(), user.getAccessToken());
	};

	public static boolean nameTagBadges() {
		return ModuleRegistry.INTERFACE == null || ModuleRegistry.INTERFACE.nameTagBadges.get();
	}

	public static String tabFormat() {
		if (ModuleRegistry.INTERFACE == null) return "badge_tag";
		String format = ModuleRegistry.INTERFACE.tabRanks.get();
		return "off".equals(format) ? "" : format;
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

	public KeyMapping openMenuKey() {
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
		// Snowball's screens blur the world behind them when the look and the setting ask for it.
		dev.snowballclient.client.ui.View.setBackgroundBlur(() -> theme.glass() && theme.blurBehind);
		for (ExternalModModule external : ModuleRegistry.EXTERNAL_MODS) external.syncFromRequests();
		ModuleRegistry.FPS_BOOST.arm();
		modules.clearDirty();
		savedClientSettings = config.clientSettings().toJson().toString();
		keybinds = new KeybindTracker(modules);

		KeyMapping.Category category = KeyMapping.Category.register(Identifier.fromNamespaceAndPath(MOD_ID, "main"));
		openMenuKey = KeyMappingHelper.registerKeyMapping(new KeyMapping("key.snowballclient.open_menu", InputConstants.Type.KEYSYM, DEFAULT_MENU_KEY, category));
		// Unbound until the player picks keys under Controls.
		spotifyPlayPause = KeyMappingHelper.registerKeyMapping(new KeyMapping("key.snowballclient.spotify_play_pause", InputConstants.Type.KEYSYM, InputConstants.UNKNOWN.getValue(), category));
		spotifyNext = KeyMappingHelper.registerKeyMapping(new KeyMapping("key.snowballclient.spotify_next", InputConstants.Type.KEYSYM, InputConstants.UNKNOWN.getValue(), category));
		spotifyPrevious = KeyMappingHelper.registerKeyMapping(new KeyMapping("key.snowballclient.spotify_previous", InputConstants.Type.KEYSYM, InputConstants.UNKNOWN.getValue(), category));
		NowPlaying.start();
		emoteWheelKey = KeyMappingHelper.registerKeyMapping(new KeyMapping("key.snowballclient.emote_wheel", InputConstants.Type.KEYSYM, 66, category));
		// F7 opens the Snowglass Lab, a bench for tuning the menu material; players never see it.
		if (loader.isDevelopmentEnvironment()) {
			glassLabKey = KeyMappingHelper.registerKeyMapping(new KeyMapping("key.snowballclient.glass_lab", InputConstants.Type.KEYSYM, 296, category));
		}
		CustomCapes.load(configDir);
		Looks.setShowOthers(ModuleRegistry.COSMETICS.showOthers.isOn());
		Emotes.setShowOthers(ModuleRegistry.EMOTES.isEnabled() && ModuleRegistry.EMOTES.showOthers.isOn());
		ClientLifecycleEvents.CLIENT_STOPPING.register(client -> NowPlaying.get().stop());
		ClientLifecycleEvents.CLIENT_STOPPING.register(client -> SnowglassRenderer.close());
		modules.onKeybindChanged(m -> config.saveKeybinds(modules));
		modules.onStateChanged(m -> {
			// Only keybind toggles (no screen open) produce notifications; menu clicks are already visible.
			Minecraft mc = Minecraft.getInstance();
			if (mc != null && mc.gui != null && mc.gui.screen() == null && ModuleRegistry.NOTIFICATIONS != null) {
				ModuleRegistry.NOTIFICATIONS.onModuleToggled(m);
			}
		});

		HudRenderer hud = new HudRenderer(modules, theme);
		HudElementRegistry.addLast(Identifier.fromNamespaceAndPath(MOD_ID, "hud"), hud::render);
		HudElementRegistry.replaceElement(VanillaHudElements.CROSSHAIR, original -> (graphics, deltaTracker) -> {
			Minecraft mc = Minecraft.getInstance();
			if (ModuleRegistry.CROSSHAIR != null && ModuleRegistry.CROSSHAIR.replacesVanilla(mc)) ModuleRegistry.CROSSHAIR.render(graphics);
			else original.extractRenderState(graphics, deltaTracker);
		});
		// 3D Menus as windows: drawn with the world, and the block behind a window is not outlined.
		Menu3D.supportWindows(() -> Minecraft.getInstance().level != null);
		//? if >=26.1 {
		LevelRenderEvents.COLLECT_SUBMITS.register(context -> SpatialGame.render(context.submitNodeCollector()));
		LevelRenderEvents.COLLECT_SUBMITS.register(context -> LyricsWorld.render(context.submitNodeCollector()));
		LevelRenderEvents.COLLECT_SUBMITS.register(context -> HitEffectsWorld.render(context.submitNodeCollector()));
		LevelRenderEvents.COLLECT_SUBMITS.register(context -> CrystalEffectsWorld.render(context.submitNodeCollector()));
		LevelRenderEvents.BEFORE_BLOCK_OUTLINE.register((context, outline) -> !SpatialGame.pointing());
		//?} else {
		/*WorldRenderEvents.BEFORE_ENTITIES.register(context -> SpatialGame.render(context.commandQueue()));
		WorldRenderEvents.BEFORE_ENTITIES.register(context -> LyricsWorld.render(context.commandQueue()));
		WorldRenderEvents.BEFORE_ENTITIES.register(context -> HitEffectsWorld.render(context.commandQueue()));
		WorldRenderEvents.BEFORE_ENTITIES.register(context -> CrystalEffectsWorld.render(context.commandQueue()));
		WorldRenderEvents.BEFORE_BLOCK_OUTLINE.register((context, outline) -> !SpatialGame.pointing());
		*///?}
		ClientTooltipComponentCallback.EVENT.register(data ->
				data instanceof ContainerPreview.ContainerPreviewTooltip preview ? new ClientContainerPreviewTooltip(preview) : null);
		ModuleRegistry.CONTAINER_SEARCH.install();
		ModuleRegistry.SPOTIFY.install();

		// Records the player's own hits for the Combo and Reach HUDs. Never changes the attack itself.
		AttackEntityCallback.EVENT.register((player, level, hand, entity, hit) -> {
			if (level.isClientSide() && player == Minecraft.getInstance().player) {
				Vec3 eye = player.getEyePosition();
				Vec3 point = hit != null ? hit.getLocation() : closestPoint(entity.getBoundingBox(), eye);
				ModuleRegistry.COMBAT.onAttack(entity.getId(), eye.distanceTo(point), System.currentTimeMillis());
				HitEffectsWorld.hit(entity, point, eye);
			}
			return InteractionResult.PASS;
		});

		ClientTickEvents.START_CLIENT_TICK.register(client -> ClientTicks.next());
		ClientTickEvents.END_CLIENT_TICK.register(this::onEndTick);
		ClientPlayConnectionEvents.JOIN.register((handler, sender, client) -> {
			TitleArt.release();
			ServerData server = client.getCurrentServer();
			if (server != null && !server.isLan() && !server.isRealm()) recentServers.joined(server.name, server.ip);
		});
		ClientLifecycleEvents.CLIENT_STOPPING.register(client -> saveAll());
		// Other Snowball players see this player's badge only while this game runs Snowball Client.
		SnowballPresence.start(PRESENCE_ACCOUNT, () -> ModuleRegistry.INTERFACE == null || ModuleRegistry.INTERFACE.showMe.isOn());
		SkinHooks.account = PRESENCE_ACCOUNT;
		SkinHooks.platform = new MinecraftSkinPlatform();
		ClientLifecycleEvents.CLIENT_STOPPING.register(client -> SnowballPresence.stop());
		// The launcher passes the rank the backend granted this account; the client only reads it.
		SnowballPlayers.setSelfRank(Rank.byId(System.getProperty("snowball.rank", "snowball")));
		LOGGER.info("Snowball Client initialised with {} modules", modules.all().size());
		LOGGER.info(Optimization.summary());
		StartupTimer.initFinished();
	}

	/** The title screen (vanilla's or Snowball's), once the loading overlay has gone. */
	private static boolean atTitleScreen(Minecraft mc) {
		//? if >=26.1 {
		if (mc.gui.overlay() != null) return false;
		//?} else {
		/*if (mc.getOverlay() != null) return false;
		*///?}
		return mc.gui.screen() instanceof TitleScreen || (mc.gui.screen() instanceof ViewScreen v && v.view() instanceof TitleMenuView);
	}

	private static Vec3 closestPoint(AABB box, Vec3 from) {
		return new Vec3(Mth.clamp(from.x, box.minX, box.maxX), Mth.clamp(from.y, box.minY, box.maxY), Mth.clamp(from.z, box.minZ, box.maxZ));
	}

	private void onEndTick(Minecraft mc) {
		if (!StartupTimer.reported() && atTitleScreen(mc)) LOGGER.info(StartupTimer.titleLine());
		while (openMenuKey.consumeClick()) {
			// With menus as windows, the key closes the window the crosshair is on, or opens another.
			if (mc.gui.screen() == null && mc.player != null && !SpatialGame.closePointedAt()) ViewScreen.show(new RadialMenuView(this));
		}
		while (emoteWheelKey.consumeClick()) {
			if (mc.gui.screen() == null && mc.player != null && ModuleRegistry.EMOTES.isEnabled()) ViewScreen.show(new EmoteWheelView(this));
		}
		while (glassLabKey != null && glassLabKey.consumeClick()) {
			if (mc.gui.screen() == null) ViewScreen.showOnScreen(new GlassLabView(theme));
		}
		while (spotifyPlayPause.consumeClick()) NowPlaying.get().control(NowPlaying.Action.PLAY_PAUSE);
		while (spotifyNext.consumeClick()) NowPlaying.get().control(NowPlaying.Action.NEXT);
		while (spotifyPrevious.consumeClick()) NowPlaying.get().control(NowPlaying.Action.PREVIOUS);
		if (mc.gui.screen() == null && mc.player != null && mc.isWindowActive()) {
			keybinds.tick(key -> InputConstants.isKeyDown(mc.getWindow(), key), true);
		} else {
			keybinds.releaseAll();
		}
		modules.tick();
		SpatialGame.tick(mc);
		OptionsSaver.tick(mc);

		// Build the wheel textures for the current window size in the background before the menu opens.
		if (--warmupCountdown <= 0) {
			warmupCountdown = TEXTURE_WARMUP_TICKS;
			Window window = mc.getWindow();
			RadialMetrics metrics = RadialMetrics.compute(window.getGuiScaledWidth(), window.getGuiScaledHeight(), window.getGuiScale(), theme.scale);
			wheelTextures.update(MinecraftTextures.INSTANCE, metrics.texturePixels(), theme, radialLayout);
		}

		// Taking damage ends a combo; hurtTime jumps up when the player is hurt.
		int hurtTime = mc.player != null ? mc.player.hurtTime : 0;
		if (hurtTime > lastHurtTime) ModuleRegistry.COMBAT.onHurt();
		lastHurtTime = hurtTime;

		boolean inWorld = mc.level != null && mc.player != null;
		if (inWorld && !wasInWorld) {
			showMenuHint(mc);
			if (mc.getUser() != null) {
				SnowballPlayers.setSelf(mc.getUser().getProfileId());
				// What you wear and the emotes you do are yours at once, before the backend hears of them.
				Looks.setSelf(mc.getUser().getProfileId(), () -> ModuleRegistry.COSMETICS == null ? "" : ModuleRegistry.COSMETICS.wearing());
				Looks.setSelfColour(() -> ModuleRegistry.COSMETICS == null ? "" : ModuleRegistry.COSMETICS.nameColourPicked());
				Emotes.setSelf(mc.getUser().getProfileId());
				SelfSkin.prefetch(mc.getUser().getProfileId(), MinecraftTextures.INSTANCE);
			}
			SnowballLive.start(() -> {
				if (mc.getConnection() == null) return java.util.List.of();
				return mc.getConnection().getOnlinePlayers().stream()
						.map(p -> p.getProfile().id())
						.filter(java.util.Objects::nonNull)
						.toList();
			});
			// Who is on Snowball is asked of the backend, so other people wear their badge too.
			dev.snowballclient.client.social.RankLookup.reset();
			dev.snowballclient.client.social.RankLookup.start(() -> {
				if (mc.getConnection() == null) return java.util.List.of();
				return mc.getConnection().getOnlinePlayers().stream()
						.map(p -> p.getProfile().id())
						.filter(java.util.Objects::nonNull)
						.toList();
			});
		}
		if (!inWorld && wasInWorld) {
			ModuleRegistry.COMBAT.reset();
			dev.snowballclient.client.platform.WorldCulling.forget();
			SnowballPlayers.forgetOthers();
			SnowballLive.stop();
			Looks.forgetOthers();
			CustomCapes.forgetOthers();
			dev.snowballclient.client.social.RankLookup.stop();
			saveIfDirty();
		}
		wasInWorld = inWorld;
		if (inWorld) {
			tickEmote(mc);
			tickCustomCape();
		}
		// Whether other players can see your badge, said once when it changes.
		String badgeNews = SnowballPresence.takeNews();
		if (badgeNews != null) NotificationCenter.post("Snowball badge", badgeNews);

		if (--autosaveCountdown <= 0) {
			autosaveCountdown = AUTOSAVE_TICKS;
			saveIfDirty();
		}
	}

	/**
	 * Your own emote: it ends when you walk off or attack (if Emotes says so), and the camera steps
	 * back into third person for it so you can see it, then returns.
	 */
	/**
	 * Keeps your approved custom cape known while you play, not only while its screens are open:
	 * otherwise, after a restart, nobody (you included) sees it until you open them. Others hear of
	 * a change straight away rather than at the next heartbeat.
	 */
	private void tickCustomCape() {
		CustomCapes.refreshStatus();
		int approved = CustomCapes.approvedVersion();
		if (approved != knownCapeVersion) {
			knownCapeVersion = approved;
			SnowballPresence.nudge();
		}
	}

	private void tickEmote(Minecraft mc) {
		var emotes = ModuleRegistry.EMOTES;
		boolean emoting = Emotes.playingSelf();
		if (emoting && !wasEmoting) {
			emoteX = mc.player.getX();
			emoteZ = mc.player.getZ();
		} else if (emoting && emotes.stopWhenMoving.isOn()) {
			double dx = mc.player.getX() - emoteX;
			double dz = mc.player.getZ() - emoteZ;
			if (dx * dx + dz * dz > 0.04 || mc.player.swinging) {
				Emotes.stopSelf();
				emoting = false;
			}
		}
		if (emoting && !wasEmoting && emotes.thirdPerson.isOn() && mc.options.getCameraType().isFirstPerson()) {
			cameraBeforeEmote = mc.options.getCameraType();
			mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
		}
		if (!emoting && cameraBeforeEmote != null) {
			mc.options.setCameraType(cameraBeforeEmote);
			cameraBeforeEmote = null;
		}
		wasEmoting = emoting;
	}

	private void showMenuHint(Minecraft mc) {
		if (!config.clientSettings().showMenuHint) return;
		mc.gui.hud.getChat().addClientSystemMessage(Component.translatable("snowballclient.menu.hint", openMenuKey.getTranslatedKeyMessage()));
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
