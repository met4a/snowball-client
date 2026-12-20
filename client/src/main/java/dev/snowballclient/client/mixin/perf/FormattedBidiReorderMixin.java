package dev.snowballclient.client.mixin.perf;

import dev.snowballclient.client.perf.Optimizations;
import dev.snowballclient.client.perf.text.TextLines;
import net.minecraft.client.resources.language.FormattedBidiReorder;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.util.FormattedCharSequence;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Text with nothing right-to-left in it skips the reordering pass and becomes a remembered line. */
@Mixin(FormattedBidiReorder.class)
public abstract class FormattedBidiReorderMixin {
	@Inject(method = "reorder", at = @At("HEAD"), cancellable = true)
	private static void snowball$plainLine(FormattedText text, boolean defaultRightToLeft, CallbackInfoReturnable<FormattedCharSequence> cir) {
		if (!Optimizations.TEXT_LAYOUT.on()) return;
		FormattedCharSequence line = TextLines.of(text, defaultRightToLeft);
		if (line != null) cir.setReturnValue(line);
	}
}
