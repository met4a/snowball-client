package dev.snowballclient.client.platform;

import com.mojang.authlib.minecraft.BanDetails;
import com.mojang.realmsclient.RealmsMainScreen;
import dev.snowballclient.client.SnowballClient;
import dev.snowballclient.client.gui.title.RecentServers;
import dev.snowballclient.client.ui.Canvas;
import dev.snowballclient.client.ui.PlayerScene;
import dev.snowballclient.client.ui.TitleActions;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.SharedConstants;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.PlayerFaceExtractor;
import net.minecraft.client.gui.components.toasts.SystemToast;
import net.minecraft.client.gui.screens.ConfirmScreen;
import net.minecraft.client.gui.screens.ConnectScreen;
import net.minecraft.client.gui.screens.CreditsAndAttributionScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.gui.screens.multiplayer.JoinMultiplayerScreen;
import net.minecraft.client.gui.screens.multiplayer.SafetyScreen;
import net.minecraft.client.gui.screens.options.AccessibilityOptionsScreen;
import net.minecraft.client.gui.screens.options.LanguageSelectScreen;
//? if >=26.2 {
import net.minecraft.client.gui.screens.friends.FriendsOverlayScreen;
import net.minecraft.client.gui.screens.options.OnlineOptionsScreen;
//?}
import net.minecraft.client.gui.screens.options.OptionsScreen;
import net.minecraft.client.gui.screens.worldselection.SelectWorldScreen;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.multiplayer.ServerList;
import net.minecraft.client.multiplayer.resolver.ServerAddress;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.minecraft.world.level.storage.LevelStorageSource;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;

/** The Snowball main menu's buttons on this Minecraft version: every one opens the game's own screen. */
public final class MinecraftTitleActions implements TitleActions {
	/** Where Minecraft keeps the demo's one world. */
	private static final String DEMO_WORLD = "Demo_World";
	private static final String MOD_MENU = "modmenu";

	private final TitlePlayer player = new TitlePlayer();
	private final RealmsNotices realmsNotices = new RealmsNotices();

	public MinecraftTitleActions() {
		OwnSkin.load();
	}

	private static Minecraft mc() {
		return Minecraft.getInstance();
	}

	/** Opens a Minecraft screen that returns to the Snowball menu when it is closed. */
	private static void open(Function<Screen, Screen> factory) {
		if (mc().gui.screen() instanceof ViewScreen screen) screen.openScreen(factory);
	}

	@Override
	public void drawBackdrop(Canvas c, float partialTick) {
		if (c instanceof GuiCanvas canvas && mc().gui.screen() instanceof ViewScreen screen) {
			screen.drawMenuBackdrop(canvas.graphics(), partialTick);
		}
	}

	@Override
	public String playerName() {
		return mc().getUser().getName();
	}

	@Override
	public void drawPlayerFace(Canvas c, int x, int y, int size) {
		if (!(c instanceof GuiCanvas canvas)) return;
		PlayerFaceExtractor.extractRenderState(canvas.graphics(), OwnSkin.get(), x, y, size);
	}

	@Override
	public void singleplayer() {
		open(SelectWorldScreen::new);
	}

	@Override
	public void multiplayer() {
		// Same rule as the vanilla button: the safety notice is shown until the player has accepted it.
		open(parent -> mc().options.skipMultiplayerWarning ? new JoinMultiplayerScreen(parent) : new SafetyScreen(parent));
	}

	@Override
	public String multiplayerBlockedReason() {
		Minecraft minecraft = mc();
		if (minecraft.allowsMultiplayer()) return null;
		if (!minecraft.isNameBanned()) return "Multiplayer is turned off for this account.";
		BanDetails ban = minecraft.multiplayerBan();
		return ban != null && ban.expires() != null
				? "This account is temporarily banned from multiplayer."
				: "This account is banned from multiplayer.";
	}

	@Override
	public boolean hasRealms() {
		return true;
	}

	@Override
	public void realms() {
		open(RealmsMainScreen::new);
	}

	@Override
	public void options() {
		open(parent -> new OptionsScreen(parent, mc().options, false));
	}

	@Override
	public void language() {
		open(parent -> new LanguageSelectScreen(parent, mc().options, mc().getLanguageManager()));
	}

	@Override
	public boolean hasAccessibility() {
		return true;
	}

	@Override
	public void accessibility() {
		open(parent -> new AccessibilityOptionsScreen(parent, mc().options));
	}

	@Override
	public Runnable credits() {
		return () -> open(CreditsAndAttributionScreen::new);
	}

	@Override
	public void quit() {
		mc().stop();
	}

	@Override
	public void showVanillaTitle() {
		mc().gui.setScreen(new TitleScreen());
	}

	@Override
	public String minecraftVersion() {
		return SharedConstants.getCurrentVersion().name();
	}

	@Override
	public int modCount() {
		return FabricLoader.getInstance().getAllMods().size();
	}

	// ---- The player ----

	@Override
	public SkinState skinState() {
		return OwnSkin.state();
	}

	@Override
	public void retrySkin() {
		OwnSkin.retry();
	}

	@Override
	public void drawPlayer(Canvas c, PlayerScene scene) {
		if (c instanceof GuiCanvas canvas) player.draw(canvas.graphics(), scene, OwnSkin.get());
	}

	// ---- Going online ----

	@Override
	public boolean serversAreRecent() {
		return !SnowballClient.get().recentServers().list().isEmpty();
	}

	@Override
	public List<RecentServers.Server> servers() {
		if (serversAreRecent()) return SnowballClient.get().recentServers().list();
		ServerList saved = new ServerList(mc());
		saved.load();
		List<RecentServers.Server> servers = new ArrayList<>();
		for (int i = 0; i < saved.size(); i++) servers.add(new RecentServers.Server(saved.get(i).name, saved.get(i).ip));
		return servers;
	}

	@Override
	public boolean showsAddresses() {
		return !mc().options.hideServerAddress;
	}

	@Override
	public void join(RecentServers.Server server) {
		Minecraft minecraft = mc();
		if (!minecraft.options.skipMultiplayerWarning) {
			// Not before the safety notice has been read: the way there is the Multiplayer button's.
			multiplayer();
			return;
		}
		ServerList saved = new ServerList(minecraft);
		saved.load();
		// The saved entry remembers whether this server's resource packs were allowed.
		ServerData known = saved.get(server.address());
		ServerData data = known != null ? known : new ServerData(server.name(), server.address(), ServerData.Type.OTHER);
		ConnectScreen.startConnecting(minecraft.gui.screen(), minecraft, ServerAddress.parseString(server.address()), data, false, null);
	}

	@Override
	public String realmsNews() {
		return realmsNotices.text();
	}

	@Override
	public void tick() {
		realmsNotices.tick();
	}

	//? if >=26.2 {
	@Override
	public Runnable friends() {
		if (demo()) return null;
		return () -> OnlineOptionsScreen.confirmFriendsListEnabled(mc(), () -> open(FriendsOverlayScreen::new), mc().gui.screen());
	}

	@Override
	public int friendRequests() {
		var social = mc().getPlayerSocialManager();
		return social.isFriendListEnabled() ? social.getIncomingRequests().size() : 0;
	}
	//?}

	// ---- Mods and the demo ----

	@Override
	public Runnable mods() {
		if (!FabricLoader.getInstance().isModLoaded(MOD_MENU)) return null;
		return () -> open(MinecraftTitleActions::modsScreen);
	}

	/** Mod Menu's screen, through its public API; by name, because Snowball does not need Mod Menu to run. */
	private static Screen modsScreen(Screen parent) {
		try {
			return (Screen) Class.forName("com.terraformersmc.modmenu.api.ModMenuApi").getMethod("createModsScreen", Screen.class).invoke(null, parent);
		} catch (ReflectiveOperationException | LinkageError e) {
			SnowballClient.LOGGER.warn("Mod Menu's screen could not be opened", e);
			return null;
		}
	}

	@Override
	public boolean modded() {
		return Minecraft.checkModStatus().shouldReportAsModified();
	}

	@Override
	public boolean demo() {
		return mc().isDemo();
	}

	@Override
	public boolean demoStarted() {
		try (LevelStorageSource.LevelStorageAccess world = mc().getLevelSource().createAccess(DEMO_WORLD)) {
			return world.hasWorldData();
		} catch (IOException e) {
			SystemToast.onWorldAccessFailure(mc(), DEMO_WORLD);
			SnowballClient.LOGGER.warn("Could not read the demo world", e);
			return false;
		}
	}

	@Override
	public void playDemo() {
		Screen title = mc().gui.screen();
		if (demoStarted()) mc().createWorldOpenFlows().openWorld(DEMO_WORLD, () -> mc().gui.setScreen(title));
		else mc().createWorldOpenFlows().createFreshLevel(DEMO_WORLD, MinecraftServer.DEMO_SETTINGS, WorldOptions.DEMO_OPTIONS, WorldPresets::createNormalWorldDimensions, title);
	}

	@Override
	public void resetDemo() {
		open(title -> new ConfirmScreen(yes -> {
			if (yes) deleteDemo();
			mc().gui.setScreen(title);
		}, Component.translatable("selectWorld.deleteQuestion"),
				Component.translatable("selectWorld.deleteWarning", MinecraftServer.DEMO_SETTINGS.levelName()),
				Component.translatable("selectWorld.deleteButton"), CommonComponents.GUI_CANCEL));
	}

	private static void deleteDemo() {
		try (LevelStorageSource.LevelStorageAccess world = mc().getLevelSource().createAccess(DEMO_WORLD)) {
			world.deleteLevel();
		} catch (IOException e) {
			SystemToast.onWorldDeleteFailure(mc(), DEMO_WORLD);
			SnowballClient.LOGGER.warn("Could not delete the demo world", e);
		}
	}
}
