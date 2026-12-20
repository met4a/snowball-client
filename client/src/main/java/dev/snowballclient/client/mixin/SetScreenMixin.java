package dev.snowballclient.client.mixin;

import dev.snowballclient.client.platform.SnowballTitle;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.screens.Screen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/**
 * Replaces the title screen with Snowball's main menu as it is opened. It looks at the screen just before
 * Minecraft keeps it, because closing a screen outside a world opens the title screen from within this method.
 */
//? if >=26.1 {
@Mixin(Gui.class)
//?} else {
/*@Mixin(Minecraft.class)
*///?}
public class SetScreenMixin {
	@ModifyVariable(method = "setScreen", at = @At(value = "LOAD", ordinal = 1), argsOnly = true)
	private Screen snowball$mainMenu(Screen screen) {
		return SnowballTitle.replace(screen);
	}
}
