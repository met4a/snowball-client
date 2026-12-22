package dev.snowballclient.client.perf;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Predicate;

/**
 * One of Snowball's own engine optimisations: what it is called, which mixins it needs, and which mods
 * already do the same job (it then stays out). {@link OptimizationPlugin} asks before any mixin is
 * applied, so nothing here may touch Minecraft classes. Each Minecraft version lists its own in
 * {@link Optimizations}.
 *
 * <p>Two ways to switch one off: the Engine Tweaks rows in the menu, at any time, and the
 * JVM property {@code -Dsnowball.disable=text-layout,particle-light} (or {@code all}), which leaves
 * Minecraft's own code untouched.
 */
public final class Optimization {
	public static final String KILL_SWITCH = "snowball.disable";

	private final String id;
	private final String name;
	private final String description;
	private final List<String> sameJob;
	private final List<String> mixins;
	/** Mods it would get in the way of, each with the reason. */
	private final Map<String, String> notWith = new LinkedHashMap<>();
	/** Why it is not installed, or null when its mixins are in. Decided once, before the game starts. */
	private String blocked = "not installed";
	/** The player's switch in the menu. */
	private boolean wanted = true;
	private boolean on;

	Optimization(String id, String name, String description, List<String> sameJob, String... mixins) {
		this.id = id;
		this.name = name;
		this.description = description;
		this.sameJob = sameJob;
		this.mixins = List.of(mixins);
	}

	/** Stays out when this mod is installed, for a reason other than doing the same job. */
	Optimization notWith(String mod, String reason) {
		notWith.put(mod, reason);
		return this;
	}

	public String id() {
		return id;
	}

	/** Its row in the menu. */
	public String name() {
		return name;
	}

	public String description() {
		return description;
	}

	List<String> mixins() {
		return mixins;
	}

	/** Whether its hooks should do anything. Read on hot paths, so it is a plain field. */
	public boolean on() {
		return on;
	}

	/** Null when installed, otherwise the reason it is not. */
	public String blocked() {
		return blocked;
	}

	public void setWanted(boolean wanted) {
		this.wanted = wanted;
		on = wanted && blocked == null;
	}

	/** Decides every optimisation once; called by the mixin plugin. */
	static void decide(String gameVersion, String killSwitch, Predicate<String> isLoaded) {
		for (Optimization o : Optimizations.ALL) {
			o.blocked = o.reasonToStayOut(gameVersion, killSwitch, isLoaded);
			o.setWanted(o.wanted);
		}
	}

	String reasonToStayOut(String gameVersion, String killSwitch, Predicate<String> isLoaded) {
		if (!Optimizations.GAME_VERSION.equals(gameVersion)) return "made for Minecraft " + Optimizations.GAME_VERSION;
		for (String name : killSwitch.toLowerCase(Locale.ROOT).split(",")) {
			if (name.trim().equals("all") || name.trim().equals(id)) return "-D" + KILL_SWITCH;
		}
		for (String mod : sameJob) if (isLoaded.test(mod)) return mod + " does this";
		for (Map.Entry<String, String> mod : notWith.entrySet()) if (isLoaded.test(mod.getKey())) return mod.getValue();
		return null;
	}

	/** The mixins of every optimisation that may run here, by simple class name. */
	static List<String> mixinsToApply() {
		List<String> out = new ArrayList<>();
		for (Optimization o : Optimizations.ALL) if (o.blocked == null) out.addAll(o.mixins);
		return out;
	}

	/** One line for the log: what is in, and why anything is not. */
	public static String summary() {
		List<String> in = new ArrayList<>();
		List<String> out = new ArrayList<>();
		for (Optimization o : Optimizations.ALL) {
			if (o.blocked == null) in.add(o.id);
			else out.add(o.id + " (" + o.blocked + ")");
		}
		return "Engine optimisations in: " + (in.isEmpty() ? "none" : String.join(", ", in))
				+ (out.isEmpty() ? "" : "; left out: " + String.join(", ", out));
	}
}
