package dev.snowballclient.client.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.snowballclient.client.module.ModuleRegistry;
import net.minecraft.client.KeyboardHandler;
import net.minecraft.server.permissions.PermissionCheck;
import net.minecraft.server.permissions.PermissionSet;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Slice;

/**
 * Snowball Utils' "F3+F4 without operator": opens the game mode switcher even when the client does
 * not think you may change game mode. Choosing a mode still asks the server, which decides.
 */
@Mixin(KeyboardHandler.class)
public abstract class GameModeSwitcherMixin {
	/** The permission check that follows the F3+F4 key, not the one for F3+N before it. */
	@WrapOperation(method = "handleDebugKeys",
			slice = @Slice(from = @At(value = "FIELD", target = "Lnet/minecraft/client/Options;keyDebugSwitchGameMode:Lnet/minecraft/client/KeyMapping;")),
			at = @At(value = "INVOKE", target = "Lnet/minecraft/server/permissions/PermissionCheck;check(Lnet/minecraft/server/permissions/PermissionSet;)Z", ordinal = 0))
	private boolean snowballclient$switcherWithoutOp(PermissionCheck check, PermissionSet permissions, Operation<Boolean> original) {
		if (ModuleRegistry.UTILS != null && ModuleRegistry.UTILS.switcherWithoutOp()) return true;
		return original.call(check, permissions);
	}
}
