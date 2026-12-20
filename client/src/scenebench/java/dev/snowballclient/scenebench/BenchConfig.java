package dev.snowballclient.scenebench;

import java.nio.file.Path;
import java.util.Arrays;
import java.util.List;

/** What this launch measures, read once from JVM properties. The harness does nothing without {@code -Dsnowball.scenes}. */
record BenchConfig(List<String> scenes, Path out, List<Integer> renderDistances, double warmup, double settle, double measure, boolean screenshots) {
	static final String WORLD = "snowball-bench";

	/** Null when the harness is switched off. */
	static BenchConfig read() {
		String scenes = System.getProperty("snowball.scenes");
		if (scenes == null || scenes.isBlank()) return null;
		return new BenchConfig(
				Arrays.stream(scenes.split(",")).map(String::trim).toList(),
				Path.of(System.getProperty("snowball.scenes.out", "bench-results")).toAbsolutePath(),
				Arrays.stream(System.getProperty("snowball.scenes.rd", "12").split(",")).map(s -> Integer.valueOf(s.trim())).toList(),
				number("warmup", 60), number("settle", 10), number("measure", 20),
				Boolean.getBoolean("snowball.scenes.screenshots"));
	}

	private static double number(String name, double fallback) {
		return Double.parseDouble(System.getProperty("snowball.scenes." + name, String.valueOf(fallback)));
	}
}
