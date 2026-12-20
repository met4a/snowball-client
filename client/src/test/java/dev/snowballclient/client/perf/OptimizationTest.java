package dev.snowballclient.client.perf;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class OptimizationTest {
	private static void decide(String version, String killSwitch, String... mods) {
		Optimization.decide(version, killSwitch, Set.of(mods)::contains);
	}

	@AfterEach
	void reset() {
		for (Optimization o : Optimizations.ALL) o.setWanted(true);
	}

	@Test
	void everythingRunsOnItsOwnVersion() {
		decide(Optimizations.GAME_VERSION, "");
		for (Optimization o : Optimizations.ALL) {
			assertNull(o.blocked(), o.id());
			assertTrue(o.on(), o.id());
		}
	}

	@Test
	void nothingRunsOnAnotherVersion() {
		decide("26.3", "");
		for (Optimization o : Optimizations.ALL) assertFalse(o.on(), o.id());
		assertEquals(List.of(), Optimization.mixinsToApply());
	}

	@Test
	void theKillSwitchTakesNamesOrAll() {
		decide(Optimizations.GAME_VERSION, " Text-Layout ,framebuffers");
		assertFalse(Optimizations.TEXT_LAYOUT.on());
		assertFalse(Optimizations.FRAMEBUFFERS.on());
		assertTrue(Optimizations.PARTICLE_LIGHT.on());
		assertFalse(Optimization.mixinsToApply().contains("FontMixin"));
		decide(Optimizations.GAME_VERSION, "all");
		assertEquals(List.of(), Optimization.mixinsToApply());
	}

	@Test
	void staysOutWhenAnotherModDoesTheSameJob() {
		decide(Optimizations.GAME_VERSION, "", "immediatelyfast");
		assertFalse(Optimizations.PASS_SWITCHES.on());
		assertTrue(Optimizations.TEXT_LAYOUT.on());
		assertTrue(Optimization.summary().contains("pass-switches (immediatelyfast does this)"), Optimization.summary());
	}

	@Test
	void theMenuCannotTurnOnWhatIsNotInstalled() {
		decide(Optimizations.GAME_VERSION, "text-layout");
		Optimizations.TEXT_LAYOUT.setWanted(true);
		assertFalse(Optimizations.TEXT_LAYOUT.on());
		Optimizations.PARTICLE_LIGHT.setWanted(false);
		assertFalse(Optimizations.PARTICLE_LIGHT.on());
	}

	@Test
	void everyMixinBelongsToOneOptimisation() {
		Set<String> seen = new HashSet<>();
		for (Optimization o : Optimizations.ALL) {
			assertFalse(o.mixins().isEmpty(), o.id());
			for (String mixin : o.mixins()) assertTrue(seen.add(mixin), mixin);
		}
	}
}
