package dev.snowballclient.client.ui;

import dev.snowballclient.client.emote.Pose;

/**
 * How the main menu wants the signed-in player drawn this frame. One object, filled in again every
 * frame. Positions are in GUI units and angles in degrees.
 */
public final class PlayerScene {
	/** The part of the screen the player may cover. It only changes with the window, never with the zoom. */
	public int x;
	public int y;
	public int width;
	public int height;
	/** Where the feet stand, and GUI units per block. */
	public float feetX;
	public float feetY;
	public float unit;
	/** Turn and tilt of the whole player; 0 faces the viewer. */
	public float yaw;
	public float pitch;
	/** Where the head looks, relative to the body. */
	public float headYaw;
	public float headPitch;
	/** Seconds since the menu opened; breathing and the cape follow it. */
	public float time;
	/** How fast the player is being turned, in degrees a second: the cape swings with it. */
	public float spin;
	/** The emote being done; its weight is 0 when there is none. */
	public final Pose pose = new Pose();

	// The cape hangs, stirs a little in the wind, and swings out when the player is spun. In the terms of
	// Minecraft's own cape renderer, which are the same in every version.

	/** How much of the spin the cape feels, 0 to 1. */
	public float capeSwing() {
		return Math.min(1f, Math.abs(spin) / 500f);
	}

	public float capeFlap(float swing) {
		return 3f + 1.5f * (float) Math.sin(time * 1.3f) + 14f * swing;
	}

	public float capeLean(float swing) {
		return 5f + 3f * (float) Math.sin(time * 0.8f) + 60f * swing;
	}

	/** Sideways. */
	public float capeTurn() {
		return Math.max(-20f, Math.min(20f, spin * 0.04f));
	}
}
