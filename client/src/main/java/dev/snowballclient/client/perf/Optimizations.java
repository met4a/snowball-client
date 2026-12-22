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
	/** Cheaper whole-screen clears, and none twice. Iris replaces the buffers this is about. */
	public static final Optimization FRAMEBUFFERS = new Optimization("framebuffers", "Cheaper clears", "Skip screen clears that change nothing",
			List.of("polydium", "iris"),
			//? if <26.2
			/*"MinecraftClearMixin",*/
			"GameRendererClearMixin", "GlCommandEncoderMixin");
	/** OpenGL render passes don't switch back to the window's framebuffer in between. */
	public static final Optimization PASS_SWITCHES = new Optimization("pass-switches", "Fewer buffer switches", "Stay on one framebuffer between passes",
			List.of("polydium", "iris", "immediatelyfast"),
			"GlPassMixin");

	//? if >=26.2 {
	/** Graphics API on Default starts on Vulkan. Iris can only draw shaders on OpenGL. */
	public static final Optimization VULKAN_DEFAULT = new Optimization("vulkan-default", "Vulkan by default", "Start on Vulkan, not OpenGL. Needs a restart",
			List.of(),
			"MinecraftBackendMixin").notWith("iris", "Iris needs OpenGL");

	public static final List<Optimization> ALL = List.of(TEXT_LAYOUT, PARTICLE_LIGHT, ITEM_REFRESH, FRAMEBUFFERS, PASS_SWITCHES, VULKAN_DEFAULT);
	//?} else {
	/*public static final List<Optimization> ALL = List.of(TEXT_LAYOUT, PARTICLE_LIGHT, ITEM_REFRESH, FRAMEBUFFERS, PASS_SWITCHES);
	*///?}

	private Optimizations() {
	}
}
