package dev.snowballclient.client.perf.text;

import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.FilterMode;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.gui.font.TextRenderable;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.gui.render.TextureSetup;
//? if >=26.2 {
import net.minecraft.client.renderer.state.gui.GuiElementRenderState;
import net.minecraft.util.LightCoordsUtil;
//?} else {
/*import net.minecraft.client.gui.render.state.GuiElementRenderState;
import net.minecraft.client.renderer.LightTexture;
*///?}
import org.joml.Matrix3x2fc;
import org.joml.Matrix4f;

/** One {@link CachedText.Batch} placed on the screen: what Minecraft submits per glyph, per batch. */
public record TextBatchElement(Matrix3x2fc pose, CachedText.Batch batch, ScreenRectangle scissorArea) implements GuiElementRenderState {
	@Override
	public void buildVertices(VertexConsumer vertices) {
		Matrix4f matrix = new Matrix4f().mul(pose);
		//? if >=26.2 {
		int light = LightCoordsUtil.FULL_BRIGHT;
		//?} else {
		/*int light = LightTexture.FULL_BRIGHT;
		*///?}
		for (TextRenderable glyph : batch.glyphs()) glyph.render(matrix, vertices, light, true);
	}

	@Override
	public RenderPipeline pipeline() {
		return batch.pipeline();
	}

	@Override
	public TextureSetup textureSetup() {
		return TextureSetup.singleTextureWithLightmap(batch.texture(), RenderSystem.getSamplerCache().getClampToEdge(FilterMode.NEAREST));
	}

	@Override
	public ScreenRectangle bounds() {
		return null;
	}
}
