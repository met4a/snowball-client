package dev.snowballclient.scenebench;

import dev.snowballclient.client.SnowballClient;
import dev.snowballclient.client.hud.HudModule;
import dev.snowballclient.client.module.Module;

import java.util.ArrayList;
import java.util.List;

/** Everything that touches Snowball's own classes, so the harness also runs on a game without Snowball. */
final class SnowballModules {
	private static final List<Module> switchedOn = new ArrayList<>();

	private SnowballModules() {
	}

	static void enableHud() {
		for (Module module : SnowballClient.get().modules().all()) {
			if (module instanceof HudModule && !module.isEnabled()) {
				module.setEnabled(true);
				if (module.isEnabled()) switchedOn.add(module);
			}
		}
	}

	static void restoreHud() {
		switchedOn.forEach(module -> module.setEnabled(false));
		switchedOn.clear();
	}
}
