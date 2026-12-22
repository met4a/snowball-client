package dev.snowballclient.client.perf;

//? if >=26.2 {
import net.minecraft.client.PreferredGraphicsApi;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class DefaultBackendTest {
	private static void decide(String killSwitch, String... mods) {
		Optimization.decide(Optimizations.GAME_VERSION, killSwitch, Set.of(mods)::contains);
	}

	@BeforeEach
	void installed() {
		decide("");
	}

	@AfterEach
	void reset() {
		Optimizations.VULKAN_DEFAULT.setWanted(true);
		decide("");
	}

	@Test
	void defaultStartsOnVulkan() {
		assertTrue(DefaultBackend.vulkanFirst(PreferredGraphicsApi.DEFAULT, true, true));
		assertFalse(DefaultBackend.settleOnOpenGl(PreferredGraphicsApi.DEFAULT, true));
	}

	@Test
	void thePlayersOwnPickIsKept() {
		for (PreferredGraphicsApi pick : new PreferredGraphicsApi[]{PreferredGraphicsApi.OPENGL, PreferredGraphicsApi.VULKAN}) {
			for (boolean clean : new boolean[]{true, false}) {
				assertFalse(DefaultBackend.vulkanFirst(pick, true, clean), pick.name());
				assertFalse(DefaultBackend.settleOnOpenGl(pick, clean), pick.name());
			}
		}
	}

	@Test
	void aCardWithoutVulkanStaysOnOpenGl() {
		assertFalse(DefaultBackend.vulkanFirst(PreferredGraphicsApi.DEFAULT, false, true));
	}

	@Test
	void aFailedStartEndsOnOpenGl() {
		assertFalse(DefaultBackend.vulkanFirst(PreferredGraphicsApi.DEFAULT, true, false));
		assertTrue(DefaultBackend.settleOnOpenGl(PreferredGraphicsApi.DEFAULT, false));
	}

	@Test
	void irisKeepsOpenGl() {
		decide("", "iris");
		assertFalse(DefaultBackend.vulkanFirst(PreferredGraphicsApi.DEFAULT, true, true));
		assertFalse(Optimization.mixinsToApply().contains("MinecraftBackendMixin"));
		assertTrue(Optimization.summary().contains("vulkan-default (Iris needs OpenGL)"), Optimization.summary());
	}

	@Test
	void theSwitchesTurnItOff() {
		Optimizations.VULKAN_DEFAULT.setWanted(false);
		assertFalse(DefaultBackend.vulkanFirst(PreferredGraphicsApi.DEFAULT, true, true));
		assertFalse(DefaultBackend.settleOnOpenGl(PreferredGraphicsApi.DEFAULT, false));
		Optimizations.VULKAN_DEFAULT.setWanted(true);
		decide("vulkan-default");
		assertFalse(DefaultBackend.vulkanFirst(PreferredGraphicsApi.DEFAULT, true, true));
	}
}
//?}
