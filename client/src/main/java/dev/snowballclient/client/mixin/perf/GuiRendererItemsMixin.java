package dev.snowballclient.client.mixin.perf;

import dev.snowballclient.client.perf.Optimizations;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.render.GuiRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * An enchanted or animated item in the interface is drawn into an atlas and, because it moves,
 * thrown out again at the end of every frame. At several hundred frames a second most of those
 * redraws are never seen: the screen only shows as many as it refreshes. So the atlas keeps them
 * until the screen's next refresh is due.
 *
 * <p>Applied after ImmediatelyFast, whose own atlas for animated items ends its frame at the end of
 * this method and so keeps its pictures too.
 */
@Mixin(value = GuiRenderer.class, priority = 1500)
public abstract class GuiRendererItemsMixin {
	@Unique
	private long snowball$redrawnAt;
	@Unique
	private long snowball$refreshNanos;

	/** Where the renderer moves on to the next frame, which is what marks those pictures as out of date. */
	@Unique
	//? if >=26.2 {
	private static final String NEXT_FRAME = "endFrame";
	//?} else {
	/*private static final String NEXT_FRAME = "incrementFrameNumber";
	*///?}

	@Inject(method = NEXT_FRAME, at = @At("HEAD"), cancellable = true)
	private void snowball$keepAnimatedItems(CallbackInfo ci) {
		if (!Optimizations.ITEM_REFRESH.on()) return;
		long now = System.nanoTime();
		if (now - snowball$redrawnAt < snowball$refreshNanos) {
			ci.cancel();
			return;
		}
		snowball$redrawnAt = now;
		int refreshRate = Minecraft.getInstance().getWindow().getRefreshRate();
		snowball$refreshNanos = refreshRate > 0 ? 1_000_000_000L / refreshRate : 0;
	}
}
