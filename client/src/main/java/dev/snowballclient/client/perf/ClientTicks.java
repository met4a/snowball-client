package dev.snowballclient.client.perf;

/** Counts client ticks, for values that only need working out once per tick. Render thread only. */
public final class ClientTicks {
	private static int count;

	private ClientTicks() {
	}

	public static void next() {
		count++;
	}

	public static int now() {
		return count;
	}
}
