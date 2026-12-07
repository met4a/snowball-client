package dev.snowballclient.client.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.mojang.blaze3d.vertex.PoseStack;
import dev.snowballclient.client.module.ModuleRegistry;
import dev.snowballclient.client.module.qol.SnowballUtils;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.ItemInHandRenderer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ShieldItem;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Snowball Utils' changes to the items in your own hands (first person only). */
@Mixin(ItemInHandRenderer.class)
public abstract class ItemInHandRendererMixin {
	@Unique
	private boolean snowballclient$posed;

	/** Rowing a boat lowers both hands; with a map in either, they stay up so the map can be read. */
	@WrapOperation(method = "tick", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/player/LocalPlayer;isHandsBusy()Z"))
	private boolean snowballclient$mapWhileRowing(LocalPlayer player, Operation<Boolean> original) {
		SnowballUtils utils = ModuleRegistry.UTILS;
		if (utils != null && utils.mapWhileRowing()
				&& (player.getMainHandItem().has(DataComponents.MAP_ID) || player.getOffhandItem().has(DataComponents.MAP_ID))) {
			return false;
		}
		return original.call(player);
	}

	/**
	 * During a Riptide spin the game turns every held item as it turns the trident, so a shield in the
	 * other hand swings across the view. The shield keeps its usual place instead.
	 */
	//? if >=26.1 {
	@WrapOperation(method = "submitArmWithItem", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/player/AbstractClientPlayer;isAutoSpinAttack()Z"))
	//?} else {
	/*@WrapOperation(method = "renderArmWithItem", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/player/AbstractClientPlayer;isAutoSpinAttack()Z"))
	*///?}
	private boolean snowballclient$riptideShield(AbstractClientPlayer player, Operation<Boolean> original, @Local(argsOnly = true) ItemStack itemStack) {
		SnowballUtils utils = ModuleRegistry.UTILS;
		if (utils != null && utils.riptideShield() && itemStack.getItem() instanceof ShieldItem) return false;
		return original.call(player);
	}

	/** Shield height and held item size, applied around the item alone and undone after it. */
	@Inject(method = "renderItem", at = @At("HEAD"))
	private void snowballclient$heldItemPose(LivingEntity mob, ItemStack itemStack, ItemDisplayContext type, PoseStack poseStack,
											 SubmitNodeCollector collector, int lightCoords, CallbackInfo ci) {
		snowballclient$posed = false;
		SnowballUtils utils = ModuleRegistry.UTILS;
		if (utils == null || itemStack.isEmpty() || !type.firstPerson()) return;
		float drop = itemStack.getItem() instanceof ShieldItem ? utils.shieldDrop() : 0f;
		float scale = utils.itemScale();
		if (drop == 0f && scale == 1f) return;
		poseStack.pushPose();
		snowballclient$posed = true;
		if (drop != 0f) poseStack.translate(0f, -drop, 0f);
		if (scale != 1f) poseStack.scale(scale, scale, scale);
	}

	@Inject(method = "renderItem", at = @At("RETURN"))
	private void snowballclient$heldItemPoseDone(LivingEntity mob, ItemStack itemStack, ItemDisplayContext type, PoseStack poseStack,
												 SubmitNodeCollector collector, int lightCoords, CallbackInfo ci) {
		if (!snowballclient$posed) return;
		snowballclient$posed = false;
		poseStack.popPose();
	}
}
