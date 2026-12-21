package dev.snowballclient.client.perf;

import java.util.List;

/** The engine optimisations for Minecraft 1.8.9. */
public final class Optimizations {
	static final String GAME_VERSION = "1.8.9";

	/** A line of text that stays the same is drawn as one piece instead of letter by letter. */
	public static final Optimization TEXT_LAYOUT = new Optimization("text-layout", "Remember text", "Draw unchanged text in one go",
			List.of(),
			"TextRendererMixin");
	/** A sign's lines are fitted to the sign once, not on every frame. */
	public static final Optimization SIGN_TEXT = new Optimization("sign-text", "Sign text", "Fit text to signs once",
			List.of(),
			"SignBlockEntityMixin", "SignRendererMixin", "FontChangeMixin");
	/** A particle's light is looked up once per tick instead of once per frame. */
	public static final Optimization PARTICLE_LIGHT = new Optimization("particle-light", "Particle light", "Look up particle light once per tick",
			List.of(),
			"ParticleMixin");

	public static final List<Optimization> ALL = List.of(TEXT_LAYOUT, SIGN_TEXT, PARTICLE_LIGHT);

	private Optimizations() {
	}
}
