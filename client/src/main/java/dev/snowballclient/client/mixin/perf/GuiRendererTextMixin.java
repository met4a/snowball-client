package dev.snowballclient.client.mixin.perf;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.snowballclient.client.perf.Optimizations;
import dev.snowballclient.client.perf.text.CachedText;
import dev.snowballclient.client.perf.text.TextBatchElement;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.render.GuiRenderer;
//? if >=26.2 {
import net.minecraft.client.renderer.state.gui.GuiRenderState;
//?} else {
/*import net.minecraft.client.gui.render.state.GuiRenderState;
*///?}
import net.minecraft.client.renderer.state.gui.GuiTextRenderState;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

/** Hands remembered text to the interface in batches of glyphs instead of one element per character. */
@Mixin(GuiRenderer.class)
public abstract class GuiRendererTextMixin {
	@Shadow
	@Final
	private GuiRenderState renderState;

	/** What GuiRenderer.prepareText does with each piece of text. */
	@Unique
	//? if >=26.2 {
	private static final String EACH_TEXT = "lambda$prepareText$0";
	//?} else {
	/*private static final String EACH_TEXT = "method_71058";
	*///?}

	@WrapOperation(method = EACH_TEXT, at = @At(value = "INVOKE",
			target = "Lnet/minecraft/client/gui/Font$PreparedText;visit(Lnet/minecraft/client/gui/Font$GlyphVisitor;)V"))
	private void snowball$inBatches(Font.PreparedText prepared, Font.GlyphVisitor visitor, Operation<Void> original, GuiTextRenderState text) {
		if (!(prepared instanceof CachedText known) || !Optimizations.TEXT_LAYOUT.on()) {
			original.call(prepared, visitor);
			return;
		}
		for (CachedText.Batch batch : known.batches()) {
			TextBatchElement element = new TextBatchElement(text.pose, batch, text.scissor);
			//? if >=26.2 {
			renderState.addGlyphToCurrentLayer(element);
			//?} else {
			/*renderState.submitGlyphToCurrentLayer(element);
			*///?}
		}
	}
}
