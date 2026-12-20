package dev.snowballclient.client.module;

import dev.snowballclient.client.combat.CombatTracker;
import dev.snowballclient.client.config.ClientSettings;
import dev.snowballclient.client.gui.theme.Theme;
import dev.snowballclient.client.module.client.AntiCrash;
import dev.snowballclient.client.module.client.ClientHud;
import dev.snowballclient.client.module.client.ClientHudModules;
import dev.snowballclient.client.module.client.HudLayout;
import dev.snowballclient.client.module.client.Presets;
import dev.snowballclient.client.module.client.Cosmetics;
import dev.snowballclient.client.module.client.InterfaceSettings;
import dev.snowballclient.client.module.client.Menu3D;
import dev.snowballclient.client.module.client.PvpHudModules;
import dev.snowballclient.client.module.client.Skins;
import dev.snowballclient.client.module.fps.EngineTweaks;
import dev.snowballclient.client.module.fps.FpsBoost;
import dev.snowballclient.client.module.fps.SmartCulling;
import dev.snowballclient.client.module.misc.DiscordPresenceModule;
import dev.snowballclient.client.module.misc.LyricsModule;
import dev.snowballclient.client.module.misc.NickHider;
import dev.snowballclient.client.module.misc.Notifications;
import dev.snowballclient.client.module.misc.ServerInfo;
import dev.snowballclient.client.module.misc.SessionTimer;
import dev.snowballclient.client.module.misc.SpotifyHud;
import dev.snowballclient.client.module.qol.CpsCounter;
import dev.snowballclient.client.module.qol.Keystrokes;
import dev.snowballclient.client.module.qol.NetherTravelModule;
import dev.snowballclient.client.module.qol.Snaplook;
import dev.snowballclient.client.module.qol.ToggleSprint;
import dev.snowballclient.client.module.qol.Waypoints;
import dev.snowballclient.client.module.qol.Zoom;
import dev.snowballclient.client.module.render.ArmorHud;
import dev.snowballclient.client.module.render.FovSettings;
import dev.snowballclient.client.module.render.Fullbright;
import dev.snowballclient.client.module.render.PotionHud;
import dev.snowballclient.client.module.render.RenderDistance;
import dev.snowballclient.client.module.render.VisualModules;
import dev.snowballclient.client.module.storage.StorageScreens;
import dev.snowballclient.client.perf.ModRequests;
import dev.snowballclient.client.waypoint.WaypointStore;

import java.util.Map;
import java.util.function.Predicate;

/**
 * Creates every built-in module on Minecraft 1.8.9. Only what this version can actually do is
 * registered, so the menu never shows a switch that does nothing.
 */
public final class ModuleRegistry {
	private ModuleRegistry() {
	}

	/** The player's own hits and damage, for the Combo and Reach HUDs. */
	public static final CombatTracker COMBAT = new CombatTracker();

	public static ClientHud CLIENT_HUD;
	public static InterfaceSettings INTERFACE;
	/** Capes and cosmetics are not on this version: never set, so the main menu leaves its button out. */
	public static Cosmetics COSMETICS;
	public static Menu3D MENU_3D;
	public static FpsBoost FPS_BOOST;
	public static SmartCulling CULLING;
	public static Notifications NOTIFICATIONS;
	public static Waypoints WAYPOINTS;
	public static Zoom ZOOM;
	public static Fullbright FULLBRIGHT;
	public static VisualModules.LowFire LOW_FIRE;
	public static NickHider NICK_HIDER;
	public static AntiCrash ANTI_CRASH;

	public static void registerAll(ModuleManager m, WaypointStore waypoints, Theme theme, ClientSettings clientSettings,
								   ModRequests requests, Predicate<String> isLoaded, Map<String, String> disabledJars) {
		// CLIENT
		CLIENT_HUD = m.register(new ClientHud());
		m.register(new ClientHudModules.FpsCounter());
		m.register(new ClientHudModules.PingDisplay());
		m.register(new ClientHudModules.Coordinates());
		m.register(new PvpHudModules.DirectionHud());
		m.register(new PvpHudModules.SpeedDisplay());
		m.register(new PvpHudModules.ComboCounter(COMBAT));
		m.register(new PvpHudModules.ReachDisplay(COMBAT));
		m.register(new PvpHudModules.MemoryUsage());
		m.register(new ArmorHud());
		m.register(new HudLayout());
		m.register(new Presets());
		INTERFACE = m.register(new InterfaceSettings(theme, clientSettings));
		// Minecraft 1.8.9 has no blur to put behind a menu.
		INTERFACE.blurBehind.hide();
		MENU_3D = m.register(new Menu3D());
		m.register(new Skins());
		ANTI_CRASH = m.register(new AntiCrash());

		// FPS BOOST
		FPS_BOOST = m.register(new FpsBoost());
		CULLING = m.register(new SmartCulling());
		m.register(new EngineTweaks());

		// RENDER
		FULLBRIGHT = m.register(new Fullbright());
		m.register(new FovSettings());
		m.register(new RenderDistance());
		m.register(new PotionHud());
		LOW_FIRE = m.register(new VisualModules.LowFire());

		// MISC
		m.register(new ClientHudModules.Clock());
		m.register(new ServerInfo());
		NOTIFICATIONS = m.register(new Notifications());
		m.register(new SessionTimer());
		m.register(new SpotifyHud());
		m.register(new LyricsModule());
		NICK_HIDER = m.register(new NickHider());
		m.register(new DiscordPresenceModule("1.8.9"));

		// QOL
		m.register(new Keystrokes());
		m.register(new ToggleSprint());
		WAYPOINTS = m.register(new Waypoints(waypoints));
		ZOOM = m.register(new Zoom());
		m.register(new CpsCounter());
		m.register(new Snaplook());
		m.register(new NetherTravelModule());

		// STORAGE
		m.register(new StorageScreens.Screenshots());
		m.register(new StorageScreens.ConfigProfiles());
		m.register(new StorageScreens.ModProfiles());

		m.order(ModuleCategory.CLIENT, "client_hud", "hud_layout", "skins", "fps_counter", "ping_display", "coordinates", "direction_hud",
				"speed_display", "combo_counter", "reach_display", "memory_usage", "armor_hud", "interface", "menu_3d", "anti_crash");
		m.order(ModuleCategory.RENDER, "fps_boost", "fullbright", "zoom", "potion_hud", "low_fire", "fov_settings", "render_distance");
		m.order(ModuleCategory.MISC, "nick_hider", "spotify", "lyrics", "discord_presence", "notifications", "clock", "server_info", "session_timer");
		m.order(ModuleCategory.QOL, "keystrokes", "toggle_sprint", "zoom", "snaplook", "waypoints", "nether_travel", "cps_counter", "coordinates");
	}
}
