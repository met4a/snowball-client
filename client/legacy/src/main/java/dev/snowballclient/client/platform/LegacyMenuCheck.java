package dev.snowballclient.client.platform;

import dev.snowballclient.client.SnowballClient;
import dev.snowballclient.client.gui.TitleMenuView;
import dev.snowballclient.client.ui.Keys;
import dev.snowballclient.client.ui.Target;
import net.minecraft.client.MinecraftClient;
import org.lwjgl.input.Keyboard;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/**
 * The main menu's part of the release check on Minecraft 1.8.9: turns the player, reaches every control
 * with Tab, then opens every entry and makes sure closing it comes back. An entry that fails throws.
 */
public final class LegacyMenuCheck {
	private static final int TURNED = 30;
	private static final int FOCUS = 70;

	private final MinecraftClient client;
	private final Consumer<String> screenshot;
	private final List<String> reached = new ArrayList<>();
	private List<String> entries;
	private int ticks;
	private int step;

	public LegacyMenuCheck(MinecraftClient client, Consumer<String> screenshot) {
		this.client = client;
		this.screenshot = screenshot;
	}

	/** One client tick of it. @return true once everything has been checked */
	public boolean tick() {
		ticks++;
		if (ticks < FOCUS) {
			turnPlayer(screen());
			return false;
		}
		if (entries == null) {
			reachEverything(screen());
			return false;
		}
		// Open on one step, look at it a moment later, and go back on the next.
		if (ticks % 10 != 0) return false;
		String entry = entries.get(step / 2);
		if (step % 2 == 0) {
			target(entry).press();
		} else {
			if (client.currentScreen == null || title() != null) throw new IllegalStateException("Main menu: " + entry + " opened nothing");
			SnowballClient.LOGGER.info("Main menu: {} opened {}", entry, client.currentScreen.getClass().getSimpleName());
			// What closing a screen outside a world does.
			client.setScreen(null);
			if (title() == null) throw new IllegalStateException("Closing " + entry + " does not lead back to the main menu");
		}
		return ++step == entries.size() * 2;
	}

	/** Dragged round to show their back, and put right again with the Home key. */
	private void turnPlayer(LegacyScreen screen) {
		double[] at = title().buttonCenter("Your player");
		if (ticks == 1) screen.mouseClicked((int) at[0], (int) at[1], 0);
		else if (ticks <= 11) screen.mouseDragged((int) at[0] + (ticks - 1) * 17, (int) at[1], 0, 0);
		else if (ticks == 20) screen.mouseReleased((int) at[0] + 170, (int) at[1], 0);
		else if (ticks == TURNED) screenshot.accept("check_player_back");
		else if (ticks == TURNED + 1) target("Your player").key(Keys.HOME);
	}

	private void reachEverything(LegacyScreen screen) {
		long controls = title().targets().stream().filter(Target::visible).count();
		screen.keyPressed('\t', Keyboard.KEY_TAB);
		String focused = title().targets().stream().filter(Target::focused).map(Target::label).findFirst().orElse("nothing");
		if (reached.contains(focused) || focused.equals("nothing")) throw new IllegalStateException("Tab went to " + focused + " after " + reached);
		reached.add(focused);
		if (reached.size() < controls) return;
		screenshot.accept("check_focus");
		SnowballClient.LOGGER.info("Main menu reached with the keyboard: {}", reached);
		entries = reached.stream().filter(name -> !name.equals("Quit Game") && !name.startsWith("Your ")).toList();
	}

	private Target target(String name) {
		return title().targets().stream().filter(t -> t.label().equals(name)).findFirst().orElseThrow();
	}

	private LegacyScreen screen() {
		return (LegacyScreen) client.currentScreen;
	}

	private TitleMenuView title() {
		return client.currentScreen instanceof LegacyScreen screen && screen.view() instanceof TitleMenuView view ? view : null;
	}
}
