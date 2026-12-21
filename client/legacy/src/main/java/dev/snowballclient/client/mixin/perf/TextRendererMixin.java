package dev.snowballclient.client.mixin.perf;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.snowballclient.client.perf.Optimizations;
import dev.snowballclient.client.perf.text.TextLists;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.texture.TextureManager;
import net.minecraft.resource.ResourceManager;
import net.minecraft.util.Identifier;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Lines of text that stay the same are drawn from {@link TextLists} instead of letter by letter. */
@Mixin(TextRenderer.class)
public abstract class TextRendererMixin {
	@Shadow
	private int[] characterWidths;
	@Shadow
	private byte[] glyphWidths;
	@Shadow
	private int[] colorCodes;
	@Shadow
	@Final
	private Identifier fontTexture;
	@Shadow
	@Final
	private TextureManager textureManager;
	@Shadow
	private boolean unicode;
	@Shadow
	private boolean rightToLeft;
	@Shadow
	private boolean obfuscated;
	@Shadow
	private boolean bold;
	@Shadow
	private boolean italic;
	@Shadow
	private boolean underline;
	@Shadow
	private boolean strikethrough;
	/** The colour the game keeps for the next wrapped line. */
	@Shadow
	private int color;

	/** The game's letters in the order of its font picture, taken from the first call that looks one up. */
	@Unique
	private static String snowball$glyphs;
	@Unique
	private final TextLists snowball$lists = new TextLists();
	@Unique
	private TextLists.Font snowball$font;

	@Shadow
	private Identifier getFontPage(int page) {
		throw new AssertionError();
	}

	@Shadow
	public abstract int getCharWidth(char character);

	@Inject(method = "drawLayer(Ljava/lang/String;FFIZ)I", at = @At("HEAD"), cancellable = true)
	private void snowball$fromList(String text, float x, float y, int color, boolean shadow, CallbackInfoReturnable<Integer> cir) {
		if (!Optimizations.TEXT_LAYOUT.on() || rightToLeft || text == null || text.isEmpty()) return;
		// A style still on from the layer or line before carries into this one; these three only the game draws.
		if (obfuscated || underline || strikethrough) return;
		if (snowball$font == null) {
			if (snowball$glyphs == null) getCharWidth('a');
			if (snowball$glyphs == null) return;
			snowball$font = new TextLists.Font(snowball$glyphs, characterWidths, glyphWidths, colorCodes, fontTexture, this::getFontPage, textureManager);
		}
		int width = snowball$lists.draw(snowball$font, text, x, y, color, shadow, unicode, (bold ? TextLists.BOLD : 0) | (italic ? TextLists.ITALIC : 0));
		if (width < 0) return;
		// Leaves behind what the game's own pass would, for the next layer or wrapped line.
		bold = (snowball$lists.endStyle() & TextLists.BOLD) != 0;
		italic = (snowball$lists.endStyle() & TextLists.ITALIC) != 0;
		if (snowball$lists.endColor() >= 0) this.color = snowball$lists.endColor();
		cir.setReturnValue((int) (x + width));
	}

	@WrapOperation(method = "getCharWidth", at = @At(value = "INVOKE", target = "Ljava/lang/String;indexOf(I)I"))
	private int snowball$lookUp(String glyphs, int character, Operation<Integer> original) {
		snowball$glyphs = glyphs;
		return Optimizations.TEXT_LAYOUT.on() ? TextLists.indexOf(glyphs, (char) character) : original.call(glyphs, character);
	}

	@Inject(method = "reload", at = @At("HEAD"))
	private void snowball$newFont(ResourceManager resources, CallbackInfo ci) {
		snowball$lists.clear();
	}

	@Inject(method = "setUnicode", at = @At("HEAD"))
	private void snowball$newLetters(boolean unicode, CallbackInfo ci) {
		if (unicode != this.unicode) snowball$lists.clear();
	}
}
