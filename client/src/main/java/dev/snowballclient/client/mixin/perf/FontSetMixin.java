package dev.snowballclient.client.mixin.perf;

import dev.snowballclient.client.perf.text.TextLine;
import net.minecraft.client.gui.font.FontSet;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Reloading a font (a resource pack, the Unicode font option) throws its glyph textures away, so remembered layouts go too. */
@Mixin(FontSet.class)
public abstract class FontSetMixin {
	@Inject(method = "resetTextures", at = @At("HEAD"))
	private void snowball$forgetLayouts(CallbackInfo ci) {
		TextLine.fontsChanged();
	}
}
