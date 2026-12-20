package dev.snowballclient.client.mixin.perf;

import dev.snowballclient.client.perf.text.FittedLine;
import net.minecraft.block.entity.SignBlockEntity;
import net.minecraft.text.Text;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;

/** Keeps a sign's fitted lines with the sign, so they go when it does. */
@Mixin(SignBlockEntity.class)
public class SignBlockEntityMixin implements FittedLine.Holder {
	@Shadow
	@Final
	public Text[] text;
	@Unique
	private FittedLine[] snowball$lines;

	@Override
	public FittedLine snowball$fitted(Text line) {
		if (snowball$lines == null) {
			snowball$lines = new FittedLine[text.length];
			for (int i = 0; i < text.length; i++) snowball$lines[i] = new FittedLine();
		}
		for (int i = 0; i < text.length; i++) if (text[i] == line) return snowball$lines[i];
		return null;
	}
}
