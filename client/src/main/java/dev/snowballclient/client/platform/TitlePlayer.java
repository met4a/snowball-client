package dev.snowballclient.client.platform;

import dev.snowballclient.client.emote.EmoteHolder;
import dev.snowballclient.client.ui.PlayerScene;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Options;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
//? if >=26.2 {
import net.minecraft.world.entity.EntityTypes;
//?} else {
/*import net.minecraft.world.entity.EntityType;
*///?}
import net.minecraft.world.entity.player.PlayerModelPart;
import net.minecraft.world.entity.player.PlayerSkin;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * Draws the main menu's player with Minecraft's own player renderer, so slim and wide arms, the outer
 * layer and the cape look exactly as they do in a world. There is no player yet, so what the renderer
 * would read from one is filled in here; the same objects are used every frame.
 */
final class TitlePlayer {
	private static final float TICKS = 20f;

	private final AvatarRenderState state = new AvatarRenderState();
	private final Vector3f feet = new Vector3f();
	private final Quaternionf turn = new Quaternionf();

	TitlePlayer() {
		//? if >=26.2 {
		state.entityType = EntityTypes.PLAYER;
		//?} else {
		/*state.entityType = EntityType.PLAYER;
		*///?}
		state.boundingBoxWidth = 0.6f;
		state.boundingBoxHeight = 1.8f;
		state.eyeHeight = 1.62f;
		state.scale = 1f;
		state.ageScale = 1f;
	}

	void draw(GuiGraphicsExtractor g, PlayerScene scene, PlayerSkin skin) {
		state.skin = skin;
		state.ageInTicks = scene.time * TICKS;
		state.bodyRot = 180f + scene.yaw;
		state.yRot = scene.headYaw;
		state.xRot = scene.headPitch;
		float swing = scene.capeSwing();
		state.capeFlap = scene.capeFlap(swing);
		state.capeLean = scene.capeLean(swing);
		state.capeLean2 = scene.capeTurn();
		Options options = Minecraft.getInstance().options;
		state.showHat = options.isModelPartEnabled(PlayerModelPart.HAT);
		state.showJacket = options.isModelPartEnabled(PlayerModelPart.JACKET);
		state.showLeftSleeve = options.isModelPartEnabled(PlayerModelPart.LEFT_SLEEVE);
		state.showRightSleeve = options.isModelPartEnabled(PlayerModelPart.RIGHT_SLEEVE);
		state.showLeftPants = options.isModelPartEnabled(PlayerModelPart.LEFT_PANTS_LEG);
		state.showRightPants = options.isModelPartEnabled(PlayerModelPart.RIGHT_PANTS_LEG);
		state.showCape = options.isModelPartEnabled(PlayerModelPart.CAPE);
		if ((Object) state instanceof EmoteHolder emote) {
			emote.snowball$setEmoting(scene.pose.weight > 0f);
			emote.snowball$pose().copy(scene.pose);
		}
		// Pictures of entities are placed from the middle of their area, with y down, and stand on their head.
		feet.set((scene.feetX - scene.x - scene.width / 2f) / scene.unit, (scene.feetY - scene.y - scene.height / 2f) / scene.unit, 0f);
		turn.rotationZ((float) Math.PI).rotateX((float) Math.toRadians(scene.pitch));
		int right = scene.x + scene.width;
		int bottom = scene.y + scene.height;
		//? if >=26.1 {
		g.entity(state, scene.unit, feet, turn, null, scene.x, scene.y, right, bottom);
		//?} else {
		/*g.submitEntityRenderState(state, scene.unit, feet, turn, null, scene.x, scene.y, right, bottom);
		*///?}
	}
}
