package dev.snowballclient.gametest;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.snowballclient.client.SnowballClient;
import dev.snowballclient.client.gui.ColorPickerView;
import dev.snowballclient.client.gui.HudEditorView;
import dev.snowballclient.client.gui.ModuleSettingsView;
import dev.snowballclient.client.module.Module;
import dev.snowballclient.client.module.ModuleCategory;
import dev.snowballclient.client.module.ModuleRegistry;
import dev.snowballclient.client.platform.ViewScreen;
import dev.snowballclient.client.social.Rank;
import dev.snowballclient.client.social.SnowballPlayers;
import dev.snowballclient.client.ui.Target;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.gui.screens.options.OptionsScreen;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.CompletableFuture;

import static dev.snowballclient.gametest.ClientSteps.*;

/**
 * Drives the real client: opens the radial menu at several resolutions, selects every category
 * with the mouse, toggles a module with mouse and keyboard, and checks the change is persisted.
 */
public final class SnowballMenuGameTest implements FabricClientGameTest {
	private static final Logger LOG = LoggerFactory.getLogger("SnowballClientGameTest");
	private static final int[][] RESOLUTIONS = {{1280, 720}, {1920, 1080}, {2560, 1440}, {3840, 2160}};

	@Override
	public void runTest(ClientGameTestContext context) {
		if (Boolean.getBoolean("snowball.scene") || skipped("menu")) {
			endOnTitle(context);
			return;
		}

		loadingScreen(context);
		mainMenu(context);
		try (TestSingleplayerContext world = context.worldBuilder().create()) {
			context.waitTicks(60);

			for (int[] size : RESOLUTIONS) {
				context.getInput().resizeWindow(size[0], size[1]);
				context.waitTicks(20);
				int[] actual = onClient(context, mc -> new int[]{mc.getWindow().getWidth(), mc.getWindow().getHeight()});
				openMenu(context);
				Path shot = context.takeScreenshot("menu_" + size[0] + "x" + size[1]);
				LOG.info("Menu screenshot requested {}x{}, framebuffer {}x{} -> {}", size[0], size[1], actual[0], actual[1], shot);
				closeMenu(context);
			}

			context.getInput().resizeWindow(1920, 1080);
			context.waitTicks(20);

			// The player list marks everyone known to be on Snowball Client, starting with you. Minecraft
			// only draws the list itself with more than one player, so the name is checked directly.
			String listed = onClient(context, mc -> {
				PlayerInfo info = mc.getConnection().getPlayerInfo(mc.getUser().getProfileId());
				return info == null ? "" : mc.gui.hud.getTabList().getNameForDisplay(info).getString();
			});
			// A Snowball player wears the logo alone, never a written [Snowball].
			if (!listed.startsWith(String.valueOf((char) 0xE000)) || listed.contains("[Snowball]")) {
				throw new AssertionError("The player list name is not the Snowball logo alone: " + listed);
			}
			LOG.info("Player list shows the rank: {}", listed.replace((char) 0xE000, '*'));

			// Every rank draws its own badge, so a wrong glyph shows up here rather than in game.
			for (Rank rank : Rank.values()) {
				String shown = onClient(context, mc -> {
					SnowballPlayers.setSelfRank(rank);
					PlayerInfo info = mc.getConnection().getPlayerInfo(mc.getUser().getProfileId());
					return info == null ? "" : mc.gui.hud.getTabList().getNameForDisplay(info).getString();
				});
				// Every rank wears its badge alone, never a written [Tag].
				if (!shown.startsWith(String.valueOf(rank.badge())) || shown.contains("[" + rank.tag() + "]")) {
					throw new AssertionError("Rank " + rank.id() + " is not drawn correctly: " + shown);
				}
			}
			// The player list itself, photographed: every rank wears its badge alone, at
			// every GUI scale. Minecraft only draws the list in singleplayer when an objective is shown in it.
			world.getServer().runCommand("scoreboard objectives add snowball_list dummy");
			world.getServer().runCommand("scoreboard objectives setdisplay list snowball_list");
			int guiScaleBefore = onClient(context, mc -> mc.options.guiScale().get());
			for (Rank shown : new Rank[]{Rank.SNOWBALL, Rank.PLUS, Rank.TESTER, Rank.OWNER}) {
				for (int scale = 1; scale <= 4; scale++) {
					int guiScale = scale;
					onClient(context, mc -> {
						SnowballPlayers.setSelfRank(shown);
						mc.options.guiScale().set(guiScale);
						//? if >=26.1 {
						mc.resizeGui();
						//?} else {
						/*mc.resizeDisplay();
						*///?}
						return null;
					});
					context.getInput().holdKey(KEY_TAB);
					context.waitTicks(3);
					context.takeScreenshot("tab_" + shown.id() + "_gui" + scale);
					context.getInput().releaseKey(KEY_TAB);
				}
			}
			onClient(context, mc -> {
				mc.options.guiScale().set(guiScaleBefore);
				//? if >=26.1 {
				mc.resizeGui();
				//?} else {
				/*mc.resizeDisplay();
				*///?}
				return null;
			});
			world.getServer().runCommand("scoreboard objectives remove snowball_list");

			onClient(context, mc -> {
				SnowballPlayers.setSelfRank(Rank.SNOWBALL);
				return null;
			});
			LOG.info("All {} ranks draw correctly: each as its badge alone", Rank.values().length);

			// Glass GUI: the same screen with Minecraft's background, then with Snowball's glass.
			for (boolean glass : new boolean[]{false, true}) {
				onClient(context, mc -> {
					SnowballClient.get().modules().get("glass_gui").orElseThrow().setEnabled(glass);
					return null;
				});
				context.waitTicks(5);
				context.getInput().pressKey(KEY_E);
				context.waitTicks(10);
				context.takeScreenshot(glass ? "inventory_glass" : "inventory_plain");
				context.getInput().pressKey(KEY_ESCAPE);
				context.waitTicks(5);
			}
			LOG.info("Glass GUI screenshots taken");

			// The badge above a player's head. It comes from EntityRenderer#getNameTag, which the
			// player-list checks above never touch, and it is only visible in third person.
			for (Rank shown : new Rank[]{Rank.SNOWBALL, Rank.PLUS, Rank.OWNER}) {
				onClient(context, mc -> {
					SnowballPlayers.setSelfRank(shown);
					mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_BACK);
					return null;
				});
				context.waitTicks(10);
				context.takeScreenshot("name_tag_badge_" + shown.id());
			}
			onClient(context, mc -> {
				mc.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON);
				SnowballPlayers.setSelfRank(Rank.SNOWBALL);
				return null;
			});
			context.waitTicks(5);
			LOG.info("Name tag badge screenshot taken");

			// The HUD editor draws its boxes over the real HUD.
			onClient(context, mc -> {
				SnowballClient.get().modules().get("fps_counter").orElseThrow().setEnabled(true);
				return null;
			});
			context.waitTicks(5);
			onClient(context, mc -> {
				ViewScreen.show(new HudEditorView(SnowballClient.get()));
				return null;
			});
			context.waitTicks(10);
			context.takeScreenshot("hud_editor");
			context.getInput().pressKey(KEY_ESCAPE);
			context.waitTicks(5);
			LOG.info("HUD editor opened and closed");

			// The colour menu. Menu & Accessibility lists it first, the picker changes the colour live,
			// and the new colour has to reach the wheel - the menu it is for - and be saved.
			for (int[] size : new int[][]{{1280, 720}, {1920, 1080}}) {
				context.getInput().resizeWindow(size[0], size[1]);
				context.waitTicks(10);
				onClient(context, mc -> {
					ViewScreen.show(new ModuleSettingsView(ModuleRegistry.INTERFACE, SnowballClient.get()));
					return null;
				});
				context.waitTicks(10);
				context.takeScreenshot("interface_settings_" + size[0] + "x" + size[1]);
				onClient(context, mc -> {
					ViewScreen.show(new ColorPickerView(ModuleRegistry.INTERFACE.menuColor, SnowballClient.get()));
					return null;
				});
				context.waitTicks(10);
				context.takeScreenshot("colour_picker_" + size[0] + "x" + size[1]);
				// Escape steps back one view at a time: the picker, then the settings it was opened from.
				context.getInput().pressKey(KEY_ESCAPE);
				context.waitTicks(5);
				context.getInput().pressKey(KEY_ESCAPE);
				context.waitTicks(5);
			}
			onClient(context, mc -> {
				ModuleRegistry.INTERFACE.menuColor.set(0xFFFF8AB5);
				SnowballClient.get().saveIfDirty();
				return null;
			});
			int accent = onClient(context, mc -> SnowballClient.get().theme().accent());
			if (accent != 0xFFFF8AB5) throw new AssertionError("The menu colour did not reach the theme: " + Integer.toHexString(accent));
			if (!readFile("gui.json").contains("FF8AB5")) throw new AssertionError("gui.json does not record the new menu colour");
			openMenu(context);
			context.takeScreenshot("menu_in_rose");
			closeMenu(context);
			onClient(context, mc -> {
				ModuleRegistry.INTERFACE.menuColor.reset();
				SnowballClient.get().saveIfDirty();
				return null;
			});
			LOG.info("Colour menu: picker shown, rose reached the wheel and gui.json, then reset");

			openMenu(context);
			for (ModuleCategory category : ModuleCategory.values()) {
				double[] target = onClient(context, mc -> screen(mc).segmentCenter(category.ordinal()));
				clickGui(context, target);
				context.waitFor(mc -> menu(mc) != null && menu(mc).selectedCategory() == category, 40);
				context.waitTicks(10);
				context.takeScreenshot("category_" + category.id());
			}

			// Toggle Keystrokes (first QOL row) with the mouse, then back with the keyboard.
			clickGui(context, onClient(context, mc -> screen(mc).segmentCenter(ModuleCategory.QOL.ordinal())));
			context.waitFor(mc -> screen(mc).selectedCategory() == ModuleCategory.QOL, 40);
			Module keystrokes = onClient(context, mc -> SnowballClient.get().modules().get("keystrokes").orElseThrow());
			boolean before = onClient(context, mc -> keystrokes.isEnabled());
			clickGui(context, onClient(context, mc -> screen(mc).rowCenter(0)));
			context.waitFor(mc -> keystrokes.isEnabled() != before, 40);
			context.waitTicks(10);
			context.takeScreenshot("toggle_mouse");
			// The mouse click already focused row 0, so ENTER toggles the same module back.
			context.getInput().pressKey(KEY_ENTER);
			context.waitFor(mc -> keystrokes.isEnabled() == before, 40);
			if (!before) {
				context.getInput().pressKey(KEY_ENTER);
				context.waitFor(mc -> keystrokes.isEnabled(), 40);
			}

			closeMenu(context);
			boolean grabbed = onClient(context, mc -> mc.mouseHandler.isMouseGrabbed());
			LOG.info("Mouse grabbed after closing menu: {}", grabbed);

			if (!readEnabled("keystrokes")) {
				throw new AssertionError("modules.json does not record keystrokes as enabled after closing the menu");
			}
			LOG.info("Persistence check passed: modules.json has keystrokes enabled");
			context.takeScreenshot("hud_after_toggle");
		}

		// Turning the Snowball menu off brings Minecraft's own title screen straight back.
		onClient(context, mc -> {
			ModuleRegistry.INTERFACE.customMainMenu.set(false);
			return null;
		});
		context.waitFor(mc -> mc.gui.screen() instanceof TitleScreen, 200);
		context.takeScreenshot("title_vanilla");
		LOG.info("Main menu toggle works: Minecraft's title screen is back");
		onClient(context, mc -> {
			ModuleRegistry.INTERFACE.customMainMenu.set(true);
			return null;
		});
	}

	/** The main menu that replaces Minecraft's title screen: shown at two sizes, and Options opens and returns. */
	/** Reloads the resources so the Snowball loading screen is on screen, and photographs it. */
	private static void loadingScreen(ClientGameTestContext context) {
		context.waitFor(mc -> title(mc) != null, 400);
		context.getInput().resizeWindow(1920, 1080);
		context.waitTicks(10);
		CompletableFuture<Void> reload = onClient(context, mc -> mc.reloadResourcePacks());
		context.waitTicks(4);
		context.takeScreenshot("loading_screen");
		context.waitFor(mc -> reload.isDone(), 600);
		LOG.info("Loading screen drawn during a resource reload");
	}

	private static void mainMenu(ClientGameTestContext context) {
		context.waitFor(mc -> title(mc) != null, 400);
		for (int[] size : new int[][]{{854, 480}, {1280, 720}, {1920, 1080}}) {
			context.getInput().resizeWindow(size[0], size[1]);
			context.waitTicks(40);
			context.takeScreenshot("title_" + size[0] + "x" + size[1]);
		}
		turnPlayer(context);
		keyboard(context);
		openEverything(context);
		clickGui(context, onClient(context, mc -> title(mc).buttonCenter("Options")));
		context.waitFor(mc -> mc.gui.screen() instanceof OptionsScreen, 100);
		context.takeScreenshot("title_options");
		context.getInput().pressKey(KEY_ESCAPE);
		context.waitFor(mc -> title(mc) != null, 100);
		LOG.info("Main menu opened Minecraft's options and came back");
	}

	/** Dragging turns the player to their back, scrolling zooms, and a double click puts both right again. */
	private static void turnPlayer(ClientGameTestContext context) {
		double[] at = onClient(context, mc -> title(mc).buttonCenter("Your player"));
		double scale = onClient(context, mc -> (double) mc.getWindow().getGuiScale());
		context.getInput().setCursorPos(at[0] * scale, at[1] * scale);
		context.waitTicks(2);
		context.getInput().holdMouse(0);
		for (int i = 1; i <= 10; i++) {
			context.getInput().setCursorPos((at[0] + i * 17) * scale, (at[1] + i * 2) * scale);
			context.waitTick();
		}
		context.waitTicks(10);
		context.getInput().releaseMouse(0);
		context.getInput().scroll(2);
		context.waitTicks(30);
		context.takeScreenshot("title_player_back");
		context.getInput().setCursorPos(at[0] * scale, at[1] * scale);
		context.getInput().pressMouse(0);
		context.waitTicks(1);
		context.getInput().pressMouse(0);
		context.waitTicks(40);
		context.takeScreenshot("title_player_reset");
	}

	/** Tab reaches every control, each one shows that it has the focus, and Enter uses it. */
	private static void keyboard(ClientGameTestContext context) {
		int controls = onClient(context, mc -> (int) title(mc).targets().stream().filter(Target::visible).count());
		Set<String> reached = new LinkedHashSet<>();
		for (int i = 0; i < controls; i++) {
			context.getInput().pressKey(KEY_TAB);
			context.waitTicks(2);
			String focused = onClient(context, SnowballMenuGameTest::focused);
			if (focused == null) throw new AssertionError("Tab number " + (i + 1) + " on the main menu focused nothing");
			reached.add(focused);
			if (focused.equals("Options")) context.takeScreenshot("title_focus");
		}
		if (reached.size() != controls) throw new AssertionError("Tab reached " + reached + " of " + controls + " controls on the main menu");
		for (int i = 0; i < controls && !"Options".equals(onClient(context, SnowballMenuGameTest::focused)); i++) {
			context.getInput().pressKey(KEY_TAB);
			context.waitTicks(2);
		}
		context.getInput().pressKey(KEY_ENTER);
		context.waitFor(mc -> mc.gui.screen() instanceof OptionsScreen, 100);
		backToTitle(context, "Options");
		LOG.info("Main menu reached with the keyboard: {}", reached);
	}

	private static String focused(Minecraft mc) {
		return title(mc).targets().stream().filter(Target::focused).map(Target::label).findFirst().orElse(null);
	}

	/** Every entry but Quit opens a screen, and Escape comes back to the main menu. */
	private static void openEverything(ClientGameTestContext context) {
		List<String> names = onClient(context, mc -> title(mc).targets().stream().filter(Target::visible).map(Target::label)
				.filter(name -> !name.equals("Quit Game") && !name.startsWith("Your ")).toList());
		for (String name : names) {
			clickGui(context, onClient(context, mc -> title(mc).buttonCenter(name)));
			context.waitFor(mc -> title(mc) == null, 200);
			context.waitTicks(20);
			String opened = onClient(context, mc -> mc.gui.screen() == null ? "nothing" : mc.gui.screen().getClass().getSimpleName() + " (" + mc.gui.screen().getTitle().getString() + ")");
			LOG.info("Main menu: {} opened {}", name, opened);
			backToTitle(context, name);
		}
	}

	private static void backToTitle(ClientGameTestContext context, String from) {
		for (int i = 0; i < 5 && onClient(context, mc -> title(mc) == null); i++) {
			context.getInput().pressKey(KEY_ESCAPE);
			context.waitTicks(15);
		}
		if (onClient(context, mc -> title(mc) == null)) throw new AssertionError("Escape does not lead back to the main menu from " + from);
	}

	private static String readFile(String name) {
		Path file = FabricLoader.getInstance().getConfigDir().resolve("snowballclient").resolve(name);
		try {
			return Files.readString(file);
		} catch (IOException e) {
			throw new AssertionError("Could not read " + file + ": " + e.getMessage(), e);
		}
	}

	private static boolean readEnabled(String moduleId) {
		Path file = FabricLoader.getInstance().getConfigDir().resolve("snowballclient").resolve("modules.json");
		try {
			JsonObject root = JsonParser.parseString(Files.readString(file)).getAsJsonObject();
			return root.getAsJsonObject(moduleId).get("enabled").getAsBoolean();
		} catch (IOException | RuntimeException e) {
			throw new AssertionError("Could not read " + file + ": " + e.getMessage(), e);
		}
	}
}
