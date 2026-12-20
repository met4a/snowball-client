package dev.snowballclient.scenebench;

import net.minecraft.client.Minecraft;

/** One fixed workload. The camera is a function of time alone, so every build sees the same frames. */
interface Scene {
	String id();

	/** Runs once, before the scene settles. */
	default void enter(Minecraft mc) {
	}

	/** Places the camera for the next frame; {@code seconds} stays at 0 until measuring starts. */
	void camera(Minecraft mc, double seconds);

	/** Runs every client tick while the scene is active. */
	default void tick(Minecraft mc, int tick) {
	}

	/** Puts back whatever {@link #enter} changed. */
	default void leave(Minecraft mc) {
	}
}
