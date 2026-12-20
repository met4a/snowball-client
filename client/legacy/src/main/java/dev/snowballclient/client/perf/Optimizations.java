package dev.snowballclient.client.perf;

import java.util.List;

/** The engine optimisations for Minecraft 1.8.9. */
public final class Optimizations {
	static final String GAME_VERSION = "1.8.9";

	/** A line of text that stays the same is drawn as one piece instead of letter by letter. */
	public static final Optimization TEXT_LAYOUT = new Optimization("text-layout", "Remember text", "Draw unchanged text in one go",
			List.of(),
			"TextRendererMixin");

	public static final List<Optimization> ALL = List.of(TEXT_LAYOUT);

	private Optimizations() {
	}
}
