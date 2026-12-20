package dev.snowballclient.client.module.fps;

import dev.snowballclient.client.module.Module;
import dev.snowballclient.client.module.ModuleCategory;
import dev.snowballclient.client.module.setting.BooleanSetting;
import dev.snowballclient.client.perf.Optimization;
import dev.snowballclient.client.perf.Optimizations;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * The switches for Snowball's own engine optimisations ({@link Optimizations}). They change how fast
 * the same picture is made, not the picture, so they are on unless something looks wrong.
 */
public final class EngineTweaks extends Module {
	private final Map<Optimization, BooleanSetting> switches = new LinkedHashMap<>();

	public EngineTweaks() {
		super("engine_tweaks", "Engine Tweaks", "Same picture, less work per frame", ModuleCategory.FPS_BOOST, true);
		for (Optimization optimization : Optimizations.ALL) {
			BooleanSetting setting = setting(new BooleanSetting(optimization.id().replace('-', '_'), optimization.name(), optimization.description(), true));
			setting.onChange(on -> apply());
			switches.put(optimization, setting);
		}
	}

	private void apply() {
		switches.forEach((optimization, setting) -> optimization.setWanted(isEnabled() && setting.isOn()));
	}

	@Override
	protected void onEnable() {
		apply();
	}

	@Override
	protected void onDisable() {
		apply();
	}
}
