package dev.snowballclient.client.spotify;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The now-playing card's states, its "artist · album" line and where its buttons are. */
class SpotifyCardTest {
	private static final SpotifyCard.Style SHOW_CLOSED = new SpotifyCard.Style(true, true, 170, true);
	private static final SpotifyCard.Style HIDE_CLOSED = new SpotifyCard.Style(true, true, 170, false);
	private static final Playback PLAYING = new Playback("Song", "Artist", "Album", "", 215_000, 61_000, true, 0);

	private static SpotifyCard.Model model(NowPlaying.Status status, Playback p, String problem) {
		return new SpotifyCard.Model(p, status, problem, true);
	}

	@Test
	void closedSaysSoInOneLineOrHidesAsChosen() {
		SpotifyCard.Model closed = model(NowPlaying.Status.NOT_RUNNING, Playback.NOTHING, null);
		assertEquals("Spotify isn't running", SpotifyCard.lineText(closed));
		assertEquals(0, SpotifyCard.width(String::length, closed, HIDE_CLOSED, false));
		assertEquals(SpotifyCard.PAD * 2 + "Spotify isn't running".length(), SpotifyCard.width(String::length, closed, SHOW_CLOSED, false));
		assertTrue(SpotifyCard.height(String::length, closed, SHOW_CLOSED, true) < SpotifyCard.height(String::length, model(NowPlaying.Status.PLAYING, PLAYING, null), SHOW_CLOSED, false));

		SpotifyCard.Model unreadable = model(NowPlaying.Status.UNAVAILABLE, Playback.NOTHING, NowPlaying.POWERSHELL_PROBLEM);
		assertEquals("Can't read Spotify", SpotifyCard.lineText(unreadable));
		assertTrue(SpotifyCard.width(String::length, unreadable, SHOW_CLOSED, false) <= 170, "never wider than the card");
		// The reason has a line of its own, so the headline never pushes it off the card.
		assertEquals(List.of("Can't read Spotify", NowPlaying.POWERSHELL_PROBLEM), List.of(SpotifyCard.lineParts(String::length, unreadable, SHOW_CLOSED)));
		assertEquals(List.of("Spotify isn't running"), List.of(SpotifyCard.lineParts(String::length, closed, SHOW_CLOSED)));
		// One line is as tall as the HUD's text pills; the reason adds a line.
		assertEquals(14, SpotifyCard.height(String::length, closed, SHOW_CLOSED, false));
		assertEquals(24, SpotifyCard.height(String::length, unreadable, SHOW_CLOSED, false));

		// Before the reader has had any answer nothing is known, so nothing is shown.
		assertEquals(0, SpotifyCard.width(String::length, new SpotifyCard.Model(Playback.NOTHING, NowPlaying.Status.NOT_RUNNING, null, false), SHOW_CLOSED, false));
		assertEquals(0, SpotifyCard.width(String::length, SpotifyCard.Model.of(null), SHOW_CLOSED, false));
	}

	@Test
	void theSecondLineIsArtistAndAlbum() {
		assertEquals("Artist · Album", SpotifyCard.subtitle(PLAYING));
		assertEquals("Album", SpotifyCard.subtitle(new Playback("Song", "", "Album", "", 0, 0, true, 0)));
		assertEquals("Artist", SpotifyCard.subtitle(new Playback("Song", "Artist", "", "", 0, 0, true, 0)));
		assertEquals("Paused", SpotifyCard.subtitle(new Playback("Song", "", "", "", 0, 0, false, 0)));
		assertEquals("Nothing playing", SpotifyCard.subtitle(Playback.NOTHING));
	}

	@Test
	void theButtonsAreUnderTheTextAndOnlyWhereTheyCanBeClicked() {
		SpotifyCard.Model playing = model(NowPlaying.Status.PLAYING, PLAYING, null);
		int w = SpotifyCard.width(String::length, playing, SHOW_CLOSED, true);
		int h = SpotifyCard.height(String::length, playing, SHOW_CLOSED, true);
		// The text starts right of the cover; the row is under the song's two lines.
		int left = SpotifyCard.PAD + SpotifyCard.COVER + 5;
		int rowY = SpotifyCard.PAD + 1 + 20;
		assertEquals(0, SpotifyCard.buttonAt(playing, SHOW_CLOSED, w, h, left + 1, rowY + 1));
		assertEquals(1, SpotifyCard.buttonAt(playing, SHOW_CLOSED, w, h, left + SpotifyCard.BUTTON + 2 + 5, rowY + 5));
		assertEquals(2, SpotifyCard.buttonAt(playing, SHOW_CLOSED, w, h, left + 2 * (SpotifyCard.BUTTON + 2) + 10, rowY + 10));
		assertEquals(-1, SpotifyCard.buttonAt(playing, SHOW_CLOSED, w, h, left + SpotifyCard.BUTTON, rowY + 1), "the gap between two buttons");
		assertEquals(-1, SpotifyCard.buttonAt(playing, SHOW_CLOSED, w, h, left + 1, rowY - 1), "the artist line above");
		assertEquals(-1, SpotifyCard.buttonAt(model(NowPlaying.Status.NOT_RUNNING, Playback.NOTHING, null), SHOW_CLOSED, w, h, left + 1, rowY + 1));
		assertEquals(NowPlaying.Action.PREVIOUS, SpotifyCard.action(0));
		assertEquals(NowPlaying.Action.PLAY_PAUSE, SpotifyCard.action(1));
		assertEquals(NowPlaying.Action.NEXT, SpotifyCard.action(2));

		// With nothing playing, the buttons still have their row (Play starts Spotify's last song).
		SpotifyCard.Model quiet = model(NowPlaying.Status.IDLE, Playback.NOTHING, null);
		assertTrue(SpotifyCard.height(String::length, quiet, SHOW_CLOSED, true) > SpotifyCard.height(String::length, quiet, SHOW_CLOSED, false));
		assertEquals(1, SpotifyCard.buttonAt(quiet, SHOW_CLOSED, w, SpotifyCard.height(String::length, quiet, SHOW_CLOSED, true), left + SpotifyCard.BUTTON + 4, rowY + 3));
	}

	@Test
	void aSongWithoutTimesHasNoRowUnlessItHasButtons() {
		Playback titleOnly = new Playback("Song", "Artist", "", "", 0, 0, true, 0);
		SpotifyCard.Model m = model(NowPlaying.Status.PLAYING, titleOnly, null);
		assertEquals(SpotifyCard.COVER + SpotifyCard.PAD * 2, SpotifyCard.height(String::length, m, SHOW_CLOSED, false));
		assertTrue(SpotifyCard.height(String::length, m, SHOW_CLOSED, true) > SpotifyCard.height(String::length, m, SHOW_CLOSED, false));
		assertTrue(SpotifyCard.width(String::length, m, SHOW_CLOSED, true) >= SpotifyCard.PAD + SpotifyCard.COVER + 5 + 96, "room for the buttons and a bar");
	}
}
