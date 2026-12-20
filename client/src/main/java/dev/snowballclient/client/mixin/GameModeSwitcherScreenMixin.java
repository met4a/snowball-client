package dev.snowballclient.client.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.snowballclient.client.module.ModuleRegistry;
import net.minecraft.client.gui.screens.debug.GameModeSwitcherScreen;
import net.minecraft.server.permissions.PermissionCheck;
import net.minecraft.server.permissions.PermissionSet;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** The other half of "F3+F4 without operator" (see GameModeSwitcherMixin): the chosen mode is sent to the server. */
@Mixin(GameModeSwitcherScreen.class)
public abstract class GameModeSwitcherScreenMixin {
	@WrapOperation(method = "switchToHoveredGameMode(Lnet/minecraft/client/Minecraft;Lnet/minecraft/client/gui/screens/debug/GameModeSwitcherScreen$GameModeIcon;)V",
			at = @At(value = "INVOKE", target = "Lnet/minecraft/server/permissions/PermissionCheck;check(Lnet/minecraft/server/permissions/PermissionSet;)Z"))
	private static boolean snowballclient$switcherWithoutOp(PermissionCheck check, PermissionSet permissions, Operation<Boolean> original) {
		if (ModuleRegistry.UTILS != null && ModuleRegistry.UTILS.switcherWithoutOp()) return true;
		return original.call(check, permissions);
	}
}
