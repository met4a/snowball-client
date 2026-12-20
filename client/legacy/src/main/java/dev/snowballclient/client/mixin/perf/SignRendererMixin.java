package dev.snowballclient.client.mixin.perf;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.llamalad7.mixinextras.sugar.Share;
import com.llamalad7.mixinextras.sugar.ref.LocalRef;
import dev.snowballclient.client.perf.Optimizations;
import dev.snowballclient.client.perf.text.FittedLine;
import net.minecraft.block.entity.SignBlockEntity;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.render.block.entity.SignBlockEntityRenderer;
import net.minecraft.text.Text;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import java.util.List;

/** Signs: the game breaks all four lines of every sign in sight to the sign's width again on every frame. */
@Mixin(SignBlockEntityRenderer.class)
public class SignRendererMixin {
	@WrapOperation(method = "render(Lnet/minecraft/block/entity/SignBlockEntity;DDDFI)V", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/client/util/Texts;wrapLines(Lnet/minecraft/text/Text;ILnet/minecraft/client/font/TextRenderer;ZZ)Ljava/util/List;"))
	private List<Text> snowball$fitOnce(Text text, int width, TextRenderer font, boolean keepSpaces, boolean forceColour, Operation<List<Text>> original,
										@Local(argsOnly = true) SignBlockEntity sign, @Share("fitted") LocalRef<FittedLine> share) {
		FittedLine fitted = Optimizations.SIGN_TEXT.on() ? ((FittedLine.Holder) sign).snowball$fitted(text) : null;
		share.set(fitted);
		if (fitted == null) return original.call(text, width, font, keepSpaces, forceColour);
		if (!fitted.isFor(text)) fitted.set(text, original.call(text, width, font, keepSpaces, forceColour));
		return fitted.lines;
	}

	@WrapOperation(method = "render(Lnet/minecraft/block/entity/SignBlockEntity;DDDFI)V", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/text/Text;asFormattedString()Ljava/lang/String;"))
	private String snowball$formatOnce(Text text, Operation<String> original, @Share("fitted") LocalRef<FittedLine> share) {
		FittedLine fitted = share.get();
		if (fitted == null) return original.call(text);
		if (fitted.drawn == null) fitted.drawn = original.call(text);
		return fitted.drawn;
	}
}
