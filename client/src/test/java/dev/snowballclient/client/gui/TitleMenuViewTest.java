package dev.snowballclient.client.gui;

import dev.snowballclient.client.SnowballClient;
import dev.snowballclient.client.gui.title.RecentServers;
import dev.snowballclient.client.ui.Canvas;
import dev.snowballclient.client.ui.Host;
import dev.snowballclient.client.ui.Keys;
import dev.snowballclient.client.ui.PlayerScene;
import dev.snowballclient.client.ui.Target;
import dev.snowballclient.client.ui.TitleActions;
import dev.snowballclient.client.ui.UiTexture;
import dev.snowballclient.client.ui.Textures;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class TitleMenuViewTest {
	private static final int[][] SIZES = {{320, 240}, {427, 240}, {480, 270}, {640, 360}, {960, 540}, {1920, 1080}, {860, 240}};

	private record Painted(int width, int height) implements UiTexture {
	}

	/** Text is six units a character, wider than Minecraft's font usually is. */
	private static final class FakeCanvas implements Canvas {
		final List<String> drawn = new ArrayList<>();
		int depth;

		@Override public int guiWidth() { return 0; }
		@Override public int guiHeight() { return 0; }
		@Override public double guiScale() { return 1; }
		@Override public void fill(int x1, int y1, int x2, int y2, int argb) { }
		@Override public void drawText(String text, int x, int y, int argb, boolean shadow) { drawn.add(text); }
		@Override public int textWidth(String text) { return text.length() * 6; }
		@Override public int lineHeight() { return 9; }
		@Override public void push() { depth++; }
		@Override public void pop() { depth--; }
		@Override public void translate(float x, float y) { }
		@Override public void scale(float x, float y) { }
		@Override public void rotate(float radians) { }
		@Override public void drawTexture(UiTexture texture, int x, int y, int width, int height, int argb) { assertNotNull(texture); }
	}

	private static final class FakeActions implements TitleActions {
		final List<String> done = new ArrayList<>();
		String blocked;
		boolean demo;
		boolean noCredits;
		SkinState skin = SkinState.READY;
		List<RecentServers.Server> servers = List.of(new RecentServers.Server("A very long server name indeed", "play.example.com:25565"),
				new RecentServers.Server("", "192.0.2.1"), new RecentServers.Server("Third", "third.example"), new RecentServers.Server("Fourth", "fourth.example"));
		PlayerScene scene;

		@Override public void drawBackdrop(Canvas c, float partialTick) { }
		@Override public String playerName() { return "SixteenLetters__"; }
		@Override public void drawPlayerFace(Canvas c, int x, int y, int size) { }
		@Override public void singleplayer() { done.add("singleplayer"); }
		@Override public void multiplayer() { done.add("multiplayer"); }
		@Override public String multiplayerBlockedReason() { return blocked; }
		@Override public boolean hasRealms() { return true; }
		@Override public void realms() { done.add("realms"); }
		@Override public void options() { done.add("options"); }
		@Override public void language() { done.add("language"); }
		@Override public boolean hasAccessibility() { return true; }
		@Override public void accessibility() { done.add("accessibility"); }
		@Override public Runnable credits() { return noCredits ? null : () -> done.add("credits"); }
		@Override public void quit() { done.add("quit"); }
		@Override public void showVanillaTitle() { fail("the menu is on"); }
		@Override public String minecraftVersion() { return "26.2"; }
		@Override public int modCount() { return 50; }
		@Override public SkinState skinState() { return skin; }
		@Override public void retrySkin() { done.add("retry"); }
		@Override public void drawPlayer(Canvas c, PlayerScene s) { scene = s; }
		@Override public List<RecentServers.Server> servers() { return servers; }
		@Override public boolean serversAreRecent() { return true; }
		@Override public void join(RecentServers.Server server) { done.add("join " + server.address()); }
		@Override public String realmsNews() { return "2 invites"; }
		@Override public Runnable friends() { return demo ? null : () -> done.add("friends"); }
		@Override public int friendRequests() { return 1; }
		@Override public Runnable mods() { return () -> done.add("mods"); }
		@Override public boolean demo() { return demo; }
		@Override public void playDemo() { done.add("demo"); }
		@Override public boolean modded() { return true; }
	}

	private final FakeActions actions = new FakeActions();
	private final FakeCanvas canvas = new FakeCanvas();

	private static Host host() {
		Textures textures = (Textures) Proxy.newProxyInstance(Textures.class.getClassLoader(), new Class<?>[]{Textures.class}, (proxy, method, args) -> switch (method.getName()) {
			case "upload", "bundled" -> new Painted((int) args[1], (int) args[2]);
			case "equals" -> proxy == args[0];
			case "hashCode" -> 1;
			default -> null;
		});
		return (Host) Proxy.newProxyInstance(Host.class.getClassLoader(), new Class<?>[]{Host.class}, (proxy, method, args) -> switch (method.getName()) {
			case "textures" -> textures;
			case "guiScale" -> 1.0;
			case "inWorld" -> false;
			default -> null;
		});
	}

	private TitleMenuView shown(int width, int height) {
		TitleMenuView view = new TitleMenuView(new SnowballClient(), actions);
		view.attach(host(), width, height);
		view.render(canvas, -1, -1, 0f);
		return view;
	}

	private static Target target(TitleMenuView view, String name) {
		for (Target t : view.targets()) if (name.equals(t.label())) return t;
		throw new AssertionError("No " + name);
	}

	private static boolean overlap(Target a, Target b) {
		return a.x() < b.x() + b.width() && b.x() < a.x() + a.width() && a.y() < b.y() + b.height() && b.y() < a.y() + a.height();
	}

	@Test
	void nothingOverlapsOrLeavesTheWindowAtAnySize() {
		for (TitleActions.SkinState skin : TitleActions.SkinState.values()) {
			actions.skin = skin;
			for (int[] size : SIZES) {
				String at = size[0] + "x" + size[1];
				List<? extends Target> all = shown(size[0], size[1]).targets().stream().filter(Target::visible).toList();
				for (Target a : all) {
					assertTrue(a.x() >= 0 && a.y() >= 0 && a.x() + a.width() <= size[0] && a.y() + a.height() <= size[1], a.label() + " leaves the window at " + at);
					assertTrue(a.width() > 0 && a.height() > 0, a.label() + " has no size at " + at);
					for (Target b : all) {
						if (a != b) assertFalse(overlap(a, b), a.label() + " covers " + b.label() + " at " + at);
					}
				}
			}
		}
		assertEquals(0, canvas.depth, "every push has its pop");
	}

	@Test
	void theServerCardGivesWayToThePlayerWhenThereIsNoRoom() {
		assertThrows(AssertionError.class, () -> target(shown(320, 240), "Third"));
		target(shown(427, 240), "Third");
		assertThrows(AssertionError.class, () -> target(shown(480, 270), "Fourth"));
	}

	@Test
	void everyEntryDoesWhatItSays() {
		TitleMenuView view = shown(480, 270);
		for (String name : List.of("Singleplayer", "Multiplayer", "Realms", "Mods", "Options", "Quit Game", "Friends", "Language", "Accessibility", "Third")) {
			double[] at = view.buttonCenter(name);
			assertTrue(view.clickFrame(at[0], at[1], 0), name);
		}
		target(view, "Not affiliated with Mojang or Microsoft").press();
		assertEquals(List.of("singleplayer", "multiplayer", "realms", "mods", "options", "quit", "friends", "language", "accessibility", "join third.example", "credits"), actions.done);
	}

	@Test
	void theDisclaimerIsShownEvenWithNoCreditsToOpen() throws InterruptedException {
		actions.noCredits = true;
		TitleMenuView view = shown(854, 480);
		// The menu fades in, and text too faint to see is not drawn.
		for (int i = 0; i < 200 && !canvas.drawn.contains("Not affiliated with Mojang or Microsoft"); i++) {
			Thread.sleep(5);
			view.render(canvas, -1, -1, 0f);
		}
		assertTrue(canvas.drawn.contains("Not affiliated with Mojang or Microsoft"));
		assertThrows(AssertionError.class, () -> target(view, "Not affiliated with Mojang or Microsoft"));
	}

	@Test
	void multiplayerThatIsNotAllowedSaysWhyAndDoesNothing() {
		actions.blocked = "Multiplayer is turned off for this account.";
		TitleMenuView view = shown(480, 270);
		for (String name : List.of("Multiplayer", "Realms", "Third")) {
			Target t = target(view, name);
			assertEquals(actions.blocked, t.hint());
			t.press();
		}
		assertTrue(actions.done.isEmpty());
		double[] at = view.buttonCenter("Multiplayer");
		canvas.drawn.clear();
		view.render(canvas, (int) at[0], (int) at[1], 0f);
		assertTrue(canvas.drawn.contains(actions.blocked), "the reason is shown under the mouse");
	}

	@Test
	void theDemoHasItsOwnEntries() {
		actions.demo = true;
		TitleMenuView view = shown(480, 270);
		target(view, "Play Demo World").press();
		Target reset = target(view, "Reset Demo World");
		assertNotNull(reset.hint(), "there is no demo world yet");
		reset.press();
		assertEquals(List.of("demo"), actions.done);
		for (String name : List.of("Singleplayer", "Multiplayer", "Realms", "Third", "Friends")) assertThrows(AssertionError.class, () -> target(view, name));
	}

	@Test
	void aSkinThatFailedCanBeFetchedAgain() {
		TitleMenuView view = shown(480, 270);
		Target retry = target(view, "Your skin could not be loaded. Click to try again.");
		assertFalse(retry.visible());
		actions.skin = TitleActions.SkinState.FAILED;
		view.render(canvas, -1, -1, 0f);
		assertTrue(retry.visible());
		assertTrue(view.clickFrame(retry.x() + 2, retry.y() + 2, 0));
		assertEquals(List.of("retry"), actions.done);
	}

	@Test
	void thePlayerTurnsWithTheMouseAndTheKeysInAnAreaThatNeverChanges() {
		TitleMenuView view = shown(480, 270);
		PlayerScene scene = actions.scene;
		int[] area = {scene.x, scene.y, scene.width, scene.height};
		float yaw = scene.yaw;
		Target player = target(view, "Your player");
		double x = player.x() + player.width() / 2.0;
		double y = player.y() + player.height() / 2.0;
		assertTrue(view.clickFrame(x, y, 0));
		assertTrue(view.dragFrame(x + 40, y + 10, 0));
		assertTrue(view.releaseFrame(x + 40, y + 10, 0));
		assertTrue(view.scrollFrame(x, y, 3));
		turn(view);
		assertTrue(actions.scene.yaw > yaw + 10f);
		assertTrue(player.key(Keys.HOME));
		turn(view);
		assertEquals(yaw, actions.scene.yaw, 1f);
		assertFalse(player.key(Keys.DOWN), "Down moves the focus on");
		assertArrayEquals(area, new int[]{scene.x, scene.y, scene.width, scene.height});
	}

	private void turn(TitleMenuView view) {
		long end = System.nanoTime() + 900_000_000L;
		while (System.nanoTime() < end) view.render(canvas, -1, -1, 0f);
	}
}
