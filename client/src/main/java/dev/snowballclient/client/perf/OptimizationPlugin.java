package dev.snowballclient.client.perf;

import net.fabricmc.loader.api.FabricLoader;
import org.objectweb.asm.tree.ClassNode;
import org.spongepowered.asm.mixin.extensibility.IMixinConfigPlugin;
import org.spongepowered.asm.mixin.extensibility.IMixinInfo;

import java.util.List;
import java.util.Set;

/**
 * The one gate in front of Snowball's optimisation mixins. Their config file
 * (snowballclient.perf.mixins.json) lists none: this hands over those of the optimisations that
 * {@link Optimization} lets run here, so a switched-off one leaves the game's classes as they were.
 */
public final class OptimizationPlugin implements IMixinConfigPlugin {
	@Override
	public void onLoad(String mixinPackage) {
		FabricLoader loader = FabricLoader.getInstance();
		String game = loader.getModContainer("minecraft").map(mod -> mod.getMetadata().getVersion().getFriendlyString()).orElse("");
		Optimization.decide(game, System.getProperty(Optimization.KILL_SWITCH, ""), loader::isModLoaded);
	}

	@Override
	public boolean shouldApplyMixin(String targetClassName, String mixinClassName) {
		return true;
	}

	@Override
	public String getRefMapperConfig() {
		return null;
	}

	@Override
	public void acceptTargets(Set<String> myTargets, Set<String> otherTargets) {
	}

	@Override
	public List<String> getMixins() {
		return Optimization.mixinsToApply();
	}

	@Override
	public void preApply(String targetClassName, ClassNode targetClass, String mixinClassName, IMixinInfo mixinInfo) {
	}

	@Override
	public void postApply(String targetClassName, ClassNode targetClass, String mixinClassName, IMixinInfo mixinInfo) {
	}
}
