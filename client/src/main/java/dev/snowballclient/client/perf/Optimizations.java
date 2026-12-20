package dev.snowballclient.client.perf;

import java.util.List;

/** The engine optimisations for this jar's Minecraft version. */
public final class Optimizations {
	/** The only Minecraft version their hooks are written for. */
	//? if >=26.2 {
	static final String GAME_VERSION = "26.2";
	//?} else {
	/*static final String GAME_VERSION = "1.21.11";
	*///?}

	/** Text that did not change keeps its measured and positioned glyphs. */
	public static final Optimization TEXT_LAYOUT = new Optimization("text-layout", "Remember text", "Lay out text once instead of every frame",
			List.of("polydium", "tekst", "caxton", "modernui"),
			"FontMixin", "FontSetMixin", "FormattedBidiReorderMixin", "GuiRendererTextMixin", "GuiTextRenderStateMixin");
	/** A particle's light is looked up once per tick instead of once per frame. */
	public static final Optimization PARTICLE_LIGHT = new Optimization("particle-light", "Particle light", "Look up particle light once per tick",
			List.of("polydium", "particle_core"),
			"ParticleMixin", "QuadParticleRenderStateMixin");
	/** Enchanted and animated items in the interface are redrawn once per screen refresh, not once per frame. */
	public static final Optimization ITEM_REFRESH = new Optimization("item-refresh", "Animated items", "Redraw shimmering items once per screen refresh",
			List.of("polydium"),
			"GuiRendererItemsMixin");

	public static final List<Optimization> ALL = List.of(TEXT_LAYOUT, PARTICLE_LIGHT, ITEM_REFRESH);

	private Optimizations() {
	}
}
