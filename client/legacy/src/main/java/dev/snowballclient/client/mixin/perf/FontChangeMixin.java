package dev.snowballclient.client.mixin.perf;

import dev.snowballclient.client.perf.text.TextLists;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.resource.ResourceManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Tells whatever was measured with the old letters that they changed: another resource pack, or the
 * Unicode font switched on or off. Part of sign-text, which must notice this even when text-layout is out.
 */
@Mixin(TextRenderer.class)
public abstract class FontChangeMixin {
	@Shadow
	private boolean unicode;

	@Inject(method = "reload", at = @At("HEAD"))
	private void snowball$fontReloaded(ResourceManager resources, CallbackInfo ci) {
		TextLists.fontChanged();
	}

	@Inject(method = "setUnicode", at = @At("HEAD"))
	private void snowball$unicodeSwitched(boolean unicode, CallbackInfo ci) {
		if (unicode != this.unicode) TextLists.fontChanged();
	}
}
