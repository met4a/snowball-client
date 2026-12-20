package dev.snowballclient.client.util;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The title-screen line the launcher reads to time the game's half of a launch. */
class StartupTimerTest {
	@Test
	void theLineIsWhatTheLauncherReadsAndIsSaidOnce() {
		// launcher/src/core/process/LaunchTimer.ts readTitleLine() matches exactly this.
		assertEquals("Title screen after 14250 ms (Snowball Client start-up 312 ms)", StartupTimer.line(14_250, 312));
		StartupTimer.initStarted();
		StartupTimer.initFinished();
		String first = StartupTimer.titleLine();
		assertNotNull(first);
		assertTrue(first.matches("Title screen after \\d+ ms \\(Snowball Client start-up \\d+ ms\\)"));
		assertTrue(StartupTimer.reported());
		assertNull(StartupTimer.titleLine());
	}
}
