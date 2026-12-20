package dev.snowballclient.client.mixin.perf;

import dev.snowballclient.client.perf.Optimizations;
import dev.snowballclient.client.perf.text.TextLine;
import net.minecraft.client.renderer.state.gui.GuiTextRenderState;
import net.minecraft.util.FormattedCharSequence;
import org.joml.Matrix3x2f;
import org.joml.Matrix3x2fc;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Mutable;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Interface text is laid out at the origin and moved into place by its transform, so one layout serves
 * a line wherever it is drawn: the same stack size in every slot, or chat while it scrolls.
 */
@Mixin(GuiTextRenderState.class)
public abstract class GuiTextRenderStateMixin {
	@Shadow
	@Final
	private FormattedCharSequence text;
	@Shadow
	@Final
	@Mutable
	public Matrix3x2fc pose;
	@Shadow
	@Final
	@Mutable
	private int x;
	@Shadow
	@Final
	@Mutable
	private int y;

	@Inject(method = "<init>", at = @At("RETURN"))
	private void snowball$layOutAtOrigin(CallbackInfo ci) {
		if (!(text instanceof TextLine) || x == 0 && y == 0 || !Optimizations.TEXT_LAYOUT.on()) return;
		pose = new Matrix3x2f(pose).translate(x, y);
		x = 0;
		y = 0;
	}
}
