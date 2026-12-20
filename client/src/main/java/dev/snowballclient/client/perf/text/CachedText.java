package dev.snowballclient.client.perf.text;

import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.textures.GpuTextureView;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.font.TextRenderable;
import net.minecraft.client.gui.navigation.ScreenRectangle;

import java.util.ArrayList;
import java.util.List;

/**
 * A finished layout that is kept: Minecraft's own one, its bounds, and its glyphs grouped into
 * batches the interface can draw as one element each instead of one per character.
 */
public final class CachedText implements Font.PreparedText {
	/** Neighbouring glyphs that use the same texture and pipeline, in drawing order. */
	public record Batch(RenderPipeline pipeline, GpuTextureView texture, TextRenderable[] glyphs) {
	}

	private final Font.PreparedText text;
	private final ScreenRectangle bounds;
	private Batch[] batches;

	CachedText(Font.PreparedText text) {
		this.text = text;
		this.bounds = text.bounds();
	}

	@Override
	public void visit(Font.GlyphVisitor visitor) {
		text.visit(visitor);
	}

	@Override
	public ScreenRectangle bounds() {
		return bounds;
	}

	/** Made on first use: text in the world is drawn glyph by glyph and never needs them. */
	public Batch[] batches() {
		if (batches == null) batches = group();
		return batches;
	}

	private Batch[] group() {
		List<Batch> out = new ArrayList<>(2);
		List<TextRenderable> run = new ArrayList<>();
		text.visit(new Font.GlyphVisitor() {
			//? if >=26.2 {
			@Override
			public void acceptRenderable(TextRenderable glyph) {
				add(glyph);
			}
			//?} else {
			/*@Override
			public void acceptGlyph(TextRenderable.Styled glyph) {
				add(glyph);
			}

			@Override
			public void acceptEffect(TextRenderable effect) {
				add(effect);
			}
			*///?}

			private void add(TextRenderable glyph) {
				if (!run.isEmpty() && (run.getFirst().guiPipeline() != glyph.guiPipeline() || run.getFirst().textureView() != glyph.textureView())) close(run, out);
				run.add(glyph);
			}
		});
		close(run, out);
		return out.toArray(new Batch[0]);
	}

	private static void close(List<TextRenderable> run, List<Batch> out) {
		if (run.isEmpty()) return;
		TextRenderable first = run.getFirst();
		out.add(new Batch(first.guiPipeline(), first.textureView(), run.toArray(new TextRenderable[0])));
		run.clear();
	}
}
