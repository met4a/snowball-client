package dev.snowballclient.client.ui;

import dev.snowballclient.client.gui.title.RecentServers;

import java.util.List;

/**
 * Everything the Snowball main menu needs from the game it replaces the title screen of: the buttons
 * open Minecraft's own screens, so each version provides them.
 */
public interface TitleActions {
	/** The game's own menu backdrop (the rotating panorama). */
	void drawBackdrop(Canvas c, float partialTick);

	String playerName();

	/** Draws the player's face, or the default skin until theirs has loaded. */
	void drawPlayerFace(Canvas c, int x, int y, int size);

	void singleplayer();

	void multiplayer();

	/** Null when multiplayer can be used, otherwise why it cannot (banned, disabled by the account). */
	String multiplayerBlockedReason();

	boolean hasRealms();

	void realms();

	void options();

	void language();

	boolean hasAccessibility();

	void accessibility();

	/** Minecraft's credits and attribution screen; null when the version has none. */
	Runnable credits();

	void quit();

	/** Shows Minecraft's own title screen again (used when the player turns the Snowball menu off). */
	void showVanillaTitle();

	String minecraftVersion();

	/** How many mods are loaded, shown on the client card. */
	int modCount();

	// ---- The menu with the player in it. Minecraft 1.8.9 keeps the earlier menu and needs none of these. ----

	/** How far the player's own skin has got. */
	enum SkinState { LOADING, READY, FAILED }

	default SkinState skinState() {
		return SkinState.READY;
	}

	/** Fetches the skin again after it failed. */
	default void retrySkin() {
	}

	/** Draws the player, in their skin (or a stand-in until it has loaded) and cape. */
	default void drawPlayer(Canvas c, PlayerScene scene) {
	}

	/** Servers to offer, best first: the ones joined last or, before there are any, the saved ones. */
	default List<RecentServers.Server> servers() {
		return List.of();
	}

	/** Whether {@link #servers()} are ones this player has been on recently. */
	default boolean serversAreRecent() {
		return false;
	}

	/** False when the player has hidden server addresses in Minecraft's options. */
	default boolean showsAddresses() {
		return true;
	}

	default void join(RecentServers.Server server) {
	}

	/** What is waiting on Realms ("2 invites"), or null. */
	default String realmsNews() {
		return null;
	}

	/** Minecraft's friends list; null when the version has none. */
	default Runnable friends() {
		return null;
	}

	default int friendRequests() {
		return 0;
	}

	/** Mod Menu's list of mods; null when it is not installed. */
	default Runnable mods() {
		return null;
	}

	/** Whether the game runs as the demo, which has one world and no multiplayer. */
	default boolean demo() {
		return false;
	}

	default void playDemo() {
	}

	/** Whether there is a demo world to reset. */
	default boolean demoStarted() {
		return false;
	}

	default void resetDemo() {
	}

	/** Whether the game counts as modded, which Minecraft adds to its version line. */
	default boolean modded() {
		return false;
	}

	/** Called every tick while the menu is shown. */
	default void tick() {
	}
}
