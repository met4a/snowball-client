package dev.snowballclient.scenebench;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.Minecraft;

/** Entry point of the benchmark mod. Without {@code -Dsnowball.scenes} it registers nothing. */
public final class BenchMod implements ClientModInitializer {
	@Override
	public void onInitializeClient() {
		BenchConfig config = BenchConfig.read();
		if (config == null) return;
		BenchRun run = new BenchRun(Minecraft::getInstance, config);
		FrameRecorder.onFrameEnd(run::frame);
		ClientTickEvents.END_CLIENT_TICK.register(mc -> run.tick());
	}
}
