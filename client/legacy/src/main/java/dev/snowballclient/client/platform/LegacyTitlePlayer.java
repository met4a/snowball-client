package dev.snowballclient.client.platform;

import com.mojang.blaze3d.platform.GlStateManager;
import dev.snowballclient.client.emote.Pose;
import dev.snowballclient.client.ui.PlayerScene;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.DiffuseLighting;
import net.minecraft.client.render.entity.PlayerModelPart;
import net.minecraft.client.render.entity.model.PlayerEntityModel;
import net.minecraft.client.render.model.ModelPart;
import net.minecraft.util.Identifier;
import org.lwjgl.BufferUtils;
import org.lwjgl.opengl.GL11;

import java.nio.FloatBuffer;
import java.util.Set;

/**
 * Draws the main menu's player on Minecraft 1.8.9. Its player renderer needs a player in a world, so
 * this poses Minecraft's own player model directly, in the order and with the numbers that renderer uses.
 */
final class LegacyTitlePlayer {
	private static final int GL_DEPTH_BUFFER_BIT = 256;
	private static final float PIXEL = 1f / 16f;
	private static final float TICKS = 20f;
	private static final FloatBuffer FRONT = direction(0.2f, -1f, 1f);
	private static final FloatBuffer ABOVE = direction(-0.2f, -1f, 0f);

	/** The model for one arm width, with where its limbs are attached. */
	private static final class Body {
		final PlayerEntityModel model;
		/** In the order of {@link Pose}'s parts, and for each the second layer over it. */
		final ModelPart[] limbs;
		final ModelPart[] layers;
		final float[] pivots = new float[Pose.PARTS * 3];

		Body(boolean slim) {
			model = new PlayerEntityModel(0f, slim);
			limbs = new ModelPart[]{model.head, model.body, model.rightArm, model.leftArm, model.rightLeg, model.leftLeg};
			layers = new ModelPart[]{model.hat, model.jacket, model.rightSleeve, model.leftSleeve, model.rightPants, model.leftPants};
			for (int i = 0; i < Pose.PARTS; i++) {
				pivots[i * 3] = limbs[i].pivotX;
				pivots[i * 3 + 1] = limbs[i].pivotY;
				pivots[i * 3 + 2] = limbs[i].pivotZ;
			}
		}
	}

	private static final PlayerModelPart[] OPTIONS = {PlayerModelPart.HAT, PlayerModelPart.JACKET, PlayerModelPart.RIGHT_SLEEVE,
			PlayerModelPart.LEFT_SLEEVE, PlayerModelPart.RIGHT_PANTS_LEG, PlayerModelPart.LEFT_PANTS_LEG};

	private Body wide;
	private Body slim;

	void draw(PlayerScene scene) {
		MinecraftClient mc = MinecraftClient.getInstance();
		Body body = body(LegacyOwnSkin.slim());
		pose(body, scene);

		GlStateManager.pushMatrix();
		GlStateManager.translate(scene.feetX, scene.feetY, 500f);
		light();
		GlStateManager.scale(scene.unit, scene.unit, -scene.unit);
		GlStateManager.rotate(-scene.pitch, 1f, 0f, 0f);
		GlStateManager.rotate(scene.yaw, 0f, 1f, 0f);
		// The player renderer draws the model a little under life size and from the neck down.
		GlStateManager.scale(0.9375f, 0.9375f, 0.9375f);
		GlStateManager.translate(0f, -1.501f, 0f);

		GlStateManager.enableDepthTest();
		GlStateManager.depthMask(true);
		GlStateManager.disableCull();
		GlStateManager.enableAlphaTest();
		GlStateManager.enableTexture();
		GlStateManager.color(1f, 1f, 1f, 1f);
		mc.getTextureManager().bindTexture(LegacyOwnSkin.skin());
		GlStateManager.disableBlend();
		for (ModelPart limb : body.limbs) limb.render(PIXEL);
		GlStateManager.enableBlend();
		GlStateManager.blendFuncSeparate(770, 771, 1, 0);
		Set<?> shown = mc.options.getEnabledPlayerModelParts();
		for (int i = 0; i < body.layers.length; i++) if (shown.contains(OPTIONS[i])) body.layers[i].render(PIXEL);
		Identifier cape = LegacyOwnSkin.cape();
		if (cape != null && shown.contains(PlayerModelPart.CAPE)) {
			mc.getTextureManager().bindTexture(cape);
			cape(body.model, scene);
		}

		GlStateManager.enableCull();
		DiffuseLighting.disable();
		GlStateManager.disableRescaleNormal();
		GlStateManager.popMatrix();
		// What is drawn next belongs in front of the player, whatever its depth.
		GlStateManager.clear(GL_DEPTH_BUFFER_BIT);
		GlStateManager.color(1f, 1f, 1f, 1f);
	}

	private Body body(boolean thin) {
		if (thin) return slim == null ? slim = new Body(true) : slim;
		return wide == null ? wide = new Body(false) : wide;
	}

	/**
	 * Light from above and in front, as later versions light a player in a menu: this version's own inventory
	 * light leaves the face in the dark. It stays where it is while the player turns.
	 */
	private static void light() {
		GlStateManager.enableRescaleNormal();
		DiffuseLighting.enableNormally();
		GL11.glLight(GL11.GL_LIGHT0, GL11.GL_POSITION, FRONT);
		GL11.glLight(GL11.GL_LIGHT1, GL11.GL_POSITION, ABOVE);
	}

	/** A direction towards the light: right, down and out of the screen, and a 0 for "infinitely far away". */
	private static FloatBuffer direction(float x, float y, float z) {
		FloatBuffer buffer = BufferUtils.createFloatBuffer(4);
		buffer.put(x).put(y).put(z).put(0f).flip();
		return buffer;
	}

	/** Looking, the slow sway of resting arms, and the emote over both. */
	private static void pose(Body body, PlayerScene scene) {
		float age = scene.time * TICKS;
		for (ModelPart limb : body.limbs) turn(limb, 0f, 0f, 0f);
		turn(body.model.head, (float) Math.toRadians(scene.headPitch), (float) Math.toRadians(scene.headYaw), 0f);
		float lift = (float) Math.sin(age * 0.067f) * 0.05f;
		float spread = (float) Math.cos(age * 0.09f) * 0.05f + 0.05f;
		turn(body.model.rightArm, lift, 0f, spread);
		turn(body.model.leftArm, -lift, 0f, -spread);
		Pose pose = scene.pose;
		for (int i = 0; i < Pose.PARTS; i++) {
			ModelPart limb = body.limbs[i];
			turn(limb, pose.blend(i, 0, limb.posX), pose.blend(i, 1, limb.posY), pose.blend(i, 2, limb.posZ));
			limb.setPivot(body.pivots[i * 3] + pose.shift(i, 0), body.pivots[i * 3 + 1] + pose.shift(i, 1), body.pivots[i * 3 + 2] + pose.shift(i, 2));
			ModelPart layer = body.layers[i];
			turn(layer, limb.posX, limb.posY, limb.posZ);
			layer.setPivot(limb.pivotX, limb.pivotY, limb.pivotZ);
		}
	}

	/** This version names a part's rotation posX, posY and posZ. */
	private static void turn(ModelPart part, float x, float y, float z) {
		part.posX = x;
		part.posY = y;
		part.posZ = z;
	}

	/** The cape hangs, stirs a little in the wind, and swings out when the player is spun. */
	private static void cape(PlayerEntityModel model, PlayerScene scene) {
		float swing = scene.capeSwing();
		GlStateManager.pushMatrix();
		GlStateManager.translate(0f, 0f, 0.125f);
		GlStateManager.rotate(6f + scene.capeLean(swing) / 2f + scene.capeFlap(swing), 1f, 0f, 0f);
		GlStateManager.rotate(scene.capeTurn() / 2f, 0f, 0f, 1f);
		GlStateManager.rotate(-scene.capeTurn() / 2f, 0f, 1f, 0f);
		GlStateManager.rotate(180f, 0f, 1f, 0f);
		model.renderCape(PIXEL);
		GlStateManager.popMatrix();
	}
}
