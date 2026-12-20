package dev.snowballclient.client.util;

import java.lang.management.ManagementFactory;

/**
 * The game's half of launch time, for the launcher to read (docs/perf/README.md): how long Snowball
 * Client's own start-up took, and how long the game had been running when its title screen first
 * appeared. The launcher looks for the one line {@link #titleLine()} gives, word for word, so its
 * wording is part of that contract (launcher/src/core/process/LaunchTimer.ts).
 */
public final class StartupTimer {
	private static long initStarted;
	private static long initMs = -1;
	private static boolean reported;

	private StartupTimer() {
	}

	public static void initStarted() {
		initStarted = System.nanoTime();
	}

	public static void initFinished() {
		initMs = (System.nanoTime() - initStarted) / 1_000_000;
	}

	public static boolean reported() {
		return reported;
	}

	/** The line to log the first time the title screen is up, or null after that. */
	public static String titleLine() {
		if (reported) return null;
		reported = true;
		return line(ManagementFactory.getRuntimeMXBean().getUptime(), initMs);
	}

	static String line(long uptimeMs, long snowballMs) {
		return "Title screen after " + uptimeMs + " ms (Snowball Client start-up " + snowballMs + " ms)";
	}
}
