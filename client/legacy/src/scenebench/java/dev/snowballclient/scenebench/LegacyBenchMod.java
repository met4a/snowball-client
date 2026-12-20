package dev.snowballclient.scenebench;

import net.fabricmc.api.ClientModInitializer;

/** Entry point of the 1.8.9 benchmark mod. Without {@code -Dsnowball.scenes} it does nothing. */
public final class LegacyBenchMod implements ClientModInitializer {
	private static LegacyRun run;

	@Override
	public void onInitializeClient() {
		BenchConfig config = BenchConfig.read();
		if (config == null) return;
		run = new LegacyRun(config);
		LegacyRecorder.onFrameEnd(run::frame);
	}

	public static void tick() {
		if (run != null) run.tick();
	}
}
