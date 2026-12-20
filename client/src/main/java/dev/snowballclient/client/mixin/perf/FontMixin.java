package dev.snowballclient.client.mixin.perf;

import dev.snowballclient.client.perf.Optimizations;
import dev.snowballclient.client.perf.text.TextLine;
import net.minecraft.client.gui.Font;
import net.minecraft.util.FormattedCharSequence;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** A {@link TextLine} asked for with the same arguments as before gives the width and glyphs it had then. */
@Mixin(Font.class)
public abstract class FontMixin {
	@Unique
	private static final String PREPARE = "prepareText(Lnet/minecraft/util/FormattedCharSequence;FFIZZI)Lnet/minecraft/client/gui/Font$PreparedText;";
	@Unique
	private static final String WIDTH = "width(Lnet/minecraft/util/FormattedCharSequence;)I";

	@Inject(method = PREPARE, at = @At("HEAD"), cancellable = true)
	private void snowball$knownLayout(FormattedCharSequence text, float x, float y, int color, boolean shadow, boolean includeEmpty, int background,
									  CallbackInfoReturnable<Font.PreparedText> cir) {
		if (!(text instanceof TextLine line) || !Optimizations.TEXT_LAYOUT.on()) return;
		Font.PreparedText known = line.layout((Font) (Object) this, x, y, color, background, TextLine.kind(shadow, includeEmpty));
		if (known != null) cir.setReturnValue(known);
	}

	@Inject(method = PREPARE, at = @At("RETURN"))
	private void snowball$rememberLayout(FormattedCharSequence text, float x, float y, int color, boolean shadow, boolean includeEmpty, int background,
										 CallbackInfoReturnable<Font.PreparedText> cir) {
		if (!(text instanceof TextLine line) || !Optimizations.TEXT_LAYOUT.on()) return;
		line.remember((Font) (Object) this, x, y, color, background, TextLine.kind(shadow, includeEmpty), cir.getReturnValue());
	}

	// 1.21.11 draws the outline of glowing signs without a layout that could be kept.
	//? if >=26.2 {
	@Inject(method = "prepare8xTextOutline", at = @At("HEAD"), cancellable = true)
	private void snowball$knownOutline(FormattedCharSequence text, float x, float y, int color, CallbackInfoReturnable<Font.PreparedText> cir) {
		if (!(text instanceof TextLine line) || !Optimizations.TEXT_LAYOUT.on()) return;
		Font.PreparedText known = line.layout((Font) (Object) this, x, y, color, 0, TextLine.OUTLINE);
		if (known != null) cir.setReturnValue(known);
	}

	@Inject(method = "prepare8xTextOutline", at = @At("RETURN"))
	private void snowball$rememberOutline(FormattedCharSequence text, float x, float y, int color, CallbackInfoReturnable<Font.PreparedText> cir) {
		if (!(text instanceof TextLine line) || !Optimizations.TEXT_LAYOUT.on()) return;
		line.remember((Font) (Object) this, x, y, color, 0, TextLine.OUTLINE, cir.getReturnValue());
	}
	//?}

	@Inject(method = WIDTH, at = @At("HEAD"), cancellable = true)
	private void snowball$knownWidth(FormattedCharSequence text, CallbackInfoReturnable<Integer> cir) {
		if (!(text instanceof TextLine line) || !Optimizations.TEXT_LAYOUT.on()) return;
		int known = line.width((Font) (Object) this);
		if (known >= 0) cir.setReturnValue(known);
	}

	@Inject(method = WIDTH, at = @At("RETURN"))
	private void snowball$rememberWidth(FormattedCharSequence text, CallbackInfoReturnable<Integer> cir) {
		if (text instanceof TextLine line && Optimizations.TEXT_LAYOUT.on()) line.rememberWidth((Font) (Object) this, cir.getReturnValueI());
	}
}
