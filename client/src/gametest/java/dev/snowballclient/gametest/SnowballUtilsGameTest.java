package dev.snowballclient.gametest;

import dev.snowballclient.client.SnowballClient;
import dev.snowballclient.client.module.ModuleRegistry;
import dev.snowballclient.client.module.qol.SnowballUtils;
import dev.snowballclient.client.module.render.ArmorHud;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.gui.screens.debug.GameModeSwitcherScreen;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.ItemInHandRenderer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.lang.reflect.Field;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.List;

import static dev.snowballclient.gametest.ClientSteps.onClient;
import static org.lwjgl.glfw.GLFW.GLFW_KEY_ESCAPE;
import static org.lwjgl.glfw.GLFW.GLFW_KEY_F3;
import static org.lwjgl.glfw.GLFW.GLFW_KEY_F4;
import static org.lwjgl.glfw.GLFW.GLFW_KEY_W;

/**
 * The Armor HUD's slot layouts and Snowball Utils, in a real world.
 *
 * <p>Armor HUD: a nearly broken helmet, a chestplate, no leggings, boots and a sword, shown as a list,
 * a column of slots and a row of slots. The slots must run down or across as chosen, and the nearly
 * broken helmet must bring up the red warning, and lose it when the warning is off.
 *
 * <p>Snowball Utils, which must be on for a new player: night vision must not flicker near its end;
 * a held map must stay up while rowing a boat (and go down with the fix off); a shield's height and the
 * held item size must change the picture; a shield must look different during a Riptide spin with
 * the fix on and off; and F3+F4 must open the game mode switcher without operator status only when
 * that option is on, while the server still refuses the change.
 */
public final class SnowballUtilsGameTest implements FabricClientGameTest {
	private static final Logger LOG = LoggerFactory.getLogger("SnowballClientGameTest");

	@Override
	public void runTest(ClientGameTestContext context) {
		if (Boolean.getBoolean("snowball.scene") || ClientSteps.skipped("utils")) {
			ClientSteps.endOnTitle(context);
			return;
		}
		List<String> problems = new ArrayList<>();
		context.getInput().resizeWindow(1280, 720);
		try (TestSingleplayerContext world = context.worldBuilder().create()) {
			context.waitTicks(40);
			world.getServer().runCommand("gamemode survival @a");
			world.getServer().runCommand("time set noon");
			world.getServer().runCommand("weather clear");
			world.getServer().runCommand("effect give @a minecraft:resistance infinite 4 true");
			world.getServer().runCommand("execute as @a at @s run tp @s ~ ~ ~ 0 10");
			// The welcome line in chat and the module toasts fade before anything is photographed.
			context.waitTicks(220);
			if (!onClient(context, mc -> ModuleRegistry.UTILS.enabledByDefault() && ModuleRegistry.UTILS.isEnabled())) {
				problems.add("Snowball Utils is not on for a new player");
			}
			armorHud(context, world, problems);
			nightVision(context, world, problems);
			mapWhileRowing(context, world, problems);
			heldItems(context, world, problems);
		}
		// A world without cheats, so the player is not an operator, as on most servers.
		try (TestSingleplayerContext world = context.worldBuilder().adjustSettings(s -> s.setAllowCommands(false)).create()) {
			context.waitTicks(40);
			world.getServer().runCommand("gamemode survival @a");
			context.waitTicks(20);
			switcher(context, problems);
		}
		ClientSteps.endOnTitle(context);
		if (!problems.isEmpty()) throw new AssertionError("Armor HUD and Snowball Utils:\n  " + String.join("\n  ", problems));
		LOG.info("Armor HUD slot layouts and Snowball Utils passed");
	}

	private static ArmorHud armorHudModule() {
		return (ArmorHud) SnowballClient.get().modules().get("armor_hud").orElseThrow();
	}

	private static void armorHud(ClientGameTestContext context, TestSingleplayerContext world, List<String> problems) {
		world.getServer().runCommand("item replace entity @a armor.head with minecraft:diamond_helmet[minecraft:damage=340]");
		world.getServer().runCommand("item replace entity @a armor.chest with minecraft:iron_chestplate[minecraft:damage=100]");
		world.getServer().runCommand("item replace entity @a armor.feet with minecraft:diamond_boots");
		world.getServer().runCommand("item replace entity @a weapon.mainhand with minecraft:diamond_sword[minecraft:damage=1000]");
		// An earlier test (Sky) leaves Snowball's HUD switched off; it is on for these pictures and put back after.
		boolean wasOn = onClient(context, mc -> armorHudModule().isEnabled());
		boolean hudWasOn = onClient(context, mc -> ModuleRegistry.CLIENT_HUD.isEnabled());
		onClient(context, mc -> {
			ModuleRegistry.CLIENT_HUD.enable();
			armorHudModule().enable();
			return null;
		});
		context.waitTicks(60);
		int[][] bounds = new int[3][];
		String[] layouts = {"list", "slots_vertical", "slots_horizontal"};
		for (int i = 0; i < layouts.length; i++) {
			String layout = layouts[i];
			onClient(context, mc -> {
				armorHudModule().layout.set(layout);
				return null;
			});
			context.waitTicks(5);
			save(context, "armor_hud_" + layout);
			bounds[i] = onClient(context, mc -> armorHudModule().lastBounds().clone());
			LOG.info("Armor HUD {}: bounds {} {} {} {}", layout, bounds[i][0], bounds[i][1], bounds[i][2], bounds[i][3]);
		}
		if (!(bounds[1][3] > bounds[1][2] * 3)) problems.add("Slots vertical is not a column: " + bounds[1][2] + " wide, " + bounds[1][3] + " tall");
		if (!(bounds[2][2] > bounds[2][3] * 3)) problems.add("Slots horizontal is not a row: " + bounds[2][2] + " wide, " + bounds[2][3] + " tall");

		// The helmet has 6% left: the warning, a red !!! and a red frame, must show, and go with the setting.
		for (String layout : new String[]{"slots_vertical", "slots_horizontal"}) {
			onClient(context, mc -> {
				armorHudModule().layout.set(layout);
				armorHudModule().warn.set(true);
				return null;
			});
			context.waitTicks(5);
			int[] box = onClient(context, mc -> armorHudModule().lastBounds().clone());
			double scale = onClient(context, mc -> mc.getWindow().getGuiScale());
			int redOn = red(read(context.takeScreenshot("armor_hud_warning_" + layout)), box, scale);
			onClient(context, mc -> {
				armorHudModule().warn.set(false);
				return null;
			});
			context.waitTicks(5);
			int redOff = red(read(context.takeScreenshot("armor_hud_no_warning_" + layout)), onClient(context, mc -> armorHudModule().lastBounds().clone()), scale);
			LOG.info("Armor HUD {}: red pixels with the warning {}, without {}", layout, redOn, redOff);
			if (redOn < redOff + 40) problems.add(layout + ": the nearly broken warning does not show (red pixels " + redOn + " on, " + redOff + " off)");
		}
		onClient(context, mc -> {
			ArmorHud hud = armorHudModule();
			hud.layout.reset();
			hud.warn.reset();
			hud.setEnabled(wasOn);
			ModuleRegistry.CLIENT_HUD.setEnabled(hudWasOn);
			return null;
		});
		world.getServer().runCommand("clear @a");
	}

	private static void nightVision(ClientGameTestContext context, TestSingleplayerContext world, List<String> problems) {
		// Five seconds left: inside the last ten, where the game makes night vision flicker.
		world.getServer().runCommand("effect give @a minecraft:night_vision 5 0 true");
		context.waitTicks(5);
		float steady = lowestNightVision(context);
		onClient(context, mc -> {
			ModuleRegistry.UTILS.steadyNightVision.set(false);
			return null;
		});
		float flicker = lowestNightVision(context);
		onClient(context, mc -> {
			ModuleRegistry.UTILS.steadyNightVision.reset();
			return null;
		});
		LOG.info("Night vision in its last seconds: lowest {} with Steady night vision, {} without", steady, flicker);
		if (steady < 0.999f) problems.add("Steady night vision still dims to " + steady);
		if (flicker > 0.95f) problems.add("Without Steady night vision the game's flicker is gone too (lowest " + flicker + ")");
		world.getServer().runCommand("effect clear @a minecraft:night_vision");
	}

	/** The lowest night vision strength over a second, which holds two of the game's flickers. */
	private static float lowestNightVision(ClientGameTestContext context) {
		float lowest = 1f;
		for (int i = 0; i < 20; i++) {
			//? if >=26.1 {
			float now = onClient(context, mc -> GameRenderer.nightVisionScale(mc.player, 0f));
			//?} else {
			/*float now = onClient(context, mc -> GameRenderer.getNightVisionScale(mc.player, 0f));
			*///?}
			lowest = Math.min(lowest, now);
			context.waitTicks(1);
		}
		return lowest;
	}

	private static void mapWhileRowing(ClientGameTestContext context, TestSingleplayerContext world, List<String> problems) {
		world.getServer().runCommand("execute as @a at @s run summon minecraft:oak_boat ~ ~ ~");
		world.getServer().runCommand("execute as @a at @s run ride @s mount @e[type=minecraft:oak_boat,limit=1,sort=nearest]");
		world.getServer().runCommand("item replace entity @a weapon.mainhand with minecraft:filled_map[minecraft:map_id=0]");
		context.waitFor(mc -> mc.player != null && mc.player.getVehicle() != null, 100);
		context.waitTicks(10);

		context.getInput().holdKey(GLFW_KEY_W);
		context.waitTicks(10);
		float kept = mainHandHeight(context);
		save(context, "utils_map_while_rowing");
		onClient(context, mc -> {
			ModuleRegistry.UTILS.mapWhileRowing.set(false);
			return null;
		});
		context.waitTicks(10);
		float lowered = mainHandHeight(context);
		context.getInput().releaseKey(GLFW_KEY_W);
		onClient(context, mc -> {
			ModuleRegistry.UTILS.mapWhileRowing.reset();
			return null;
		});
		LOG.info("Rowing with a map: hand height {} with Map while rowing, {} without", kept, lowered);
		if (kept < 0.9f) problems.add("With Map while rowing the map still went down (height " + kept + ")");
		if (lowered > 0.1f) problems.add("Without Map while rowing the map stayed up (height " + lowered + "): the test did not row");

		world.getServer().runCommand("ride @a dismount");
		world.getServer().runCommand("kill @e[type=minecraft:oak_boat]");
		world.getServer().runCommand("clear @a");
		context.waitTicks(10);
	}

	private static float mainHandHeight(ClientGameTestContext context) {
		return onClient(context, mc -> {
			try {
				Field field = ItemInHandRenderer.class.getDeclaredField("mainHandHeight");
				field.setAccessible(true);
				return field.getFloat(mc.gameRenderer.itemInHandRenderer);
			} catch (ReflectiveOperationException e) {
				throw new IllegalStateException(e);
			}
		});
	}

	private static void heldItems(ClientGameTestContext context, TestSingleplayerContext world, List<String> problems) {
		world.getServer().runCommand("item replace entity @a weapon.offhand with minecraft:shield");
		world.getServer().runCommand("item replace entity @a weapon.mainhand with minecraft:trident[minecraft:enchantments={\"minecraft:riptide\":3}]");
		context.waitTicks(30);
		BufferedImage normal = shot(context, "utils_shield_100", u -> {
		});
		BufferedImage lowShield = shot(context, "utils_shield_60", u -> u.shieldHeight.set(60.0));
		BufferedImage small = shot(context, "utils_items_70", u -> {
			u.shieldHeight.reset();
			u.itemSize.set(70.0);
		});
		BufferedImage back = shot(context, "utils_items_reset", u -> u.itemSize.reset());
		int shieldMoved = changed(normal, lowShield);
		int itemsShrank = changed(normal, small);
		int noise = changed(normal, back);
		LOG.info("Held items: pixels changed by a 60% shield {}, by 70% items {}, between two default pictures {}", shieldMoved, itemsShrank, noise);
		if (shieldMoved < noise + 5000) problems.add("Shield height 60% did not move the shield (" + shieldMoved + " pixels changed)");
		if (itemsShrank < noise + 5000) problems.add("Held item size 70% did not change the held items (" + itemsShrank + " pixels changed)");

		// A Riptide spin, started on the server as a throw in water would.
		world.getServer().runOnServer(server -> server.getPlayerList().getPlayers()
				.forEach(p -> p.startAutoSpinAttack(400, 8f, new ItemStack(Items.TRIDENT))));
		context.waitFor(mc -> mc.player != null && mc.player.isAutoSpinAttack(), 100);
		context.waitTicks(5);
		BufferedImage fixed = shot(context, "utils_riptide_shield_fixed", u -> {
		});
		BufferedImage vanilla = shot(context, "utils_riptide_shield_vanilla", u -> u.riptideShield.set(false));
		onClient(context, mc -> {
			ModuleRegistry.UTILS.riptideShield.reset();
			return null;
		});
		boolean spinning = onClient(context, mc -> mc.player.isAutoSpinAttack());
		int riptide = changed(fixed, vanilla);
		LOG.info("Riptide spin: pixels changed between the shield fixed and not {} (still spinning: {})", riptide, spinning);
		if (!spinning) problems.add("The Riptide spin ended before both pictures were taken");
		else if (riptide < noise + 5000) problems.add("Shield during Riptide changed nothing (" + riptide + " pixels changed)");
		world.getServer().runCommand("clear @a");
		context.waitTicks(10);
	}

	private interface Change {
		void apply(SnowballUtils utils);
	}

	private static BufferedImage shot(ClientGameTestContext context, String name, Change change) {
		onClient(context, mc -> {
			change.apply(ModuleRegistry.UTILS);
			return null;
		});
		context.waitTicks(10);
		return read(save(context, name));
	}

	private static void switcher(ClientGameTestContext context, List<String> problems) {
		boolean refused = !pressSwitcher(context);
		onClient(context, mc -> {
			ModuleRegistry.UTILS.switcherWithoutOp.set(true);
			return null;
		});
		boolean opened = pressSwitcher(context);
		context.waitTicks(20);
		GameType mode = onClient(context, mc -> mc.gameMode.getPlayerMode());
		onClient(context, mc -> {
			ModuleRegistry.UTILS.switcherWithoutOp.reset();
			return null;
		});
		LOG.info("F3+F4 without operator status: refused by default {}, opened with the option {}, game mode after {}", refused, opened, mode);
		if (!refused) problems.add("F3+F4 opened the game mode switcher without operator status with the option off");
		if (!opened) problems.add("F3+F4 did not open the game mode switcher with F3+F4 without operator on");
		if (mode != GameType.SURVIVAL) problems.add("The server let a player without operator status change game mode, to " + mode);
	}

	/** Holds F3, presses F4 and reports whether the game mode switcher opened, then lets go of F3. */
	private static boolean pressSwitcher(ClientGameTestContext context) {
		context.getInput().holdKey(GLFW_KEY_F3);
		context.waitTicks(2);
		context.getInput().pressKey(GLFW_KEY_F4);
		context.waitTicks(5);
		boolean open = onClient(context, mc -> mc.gui.screen() instanceof GameModeSwitcherScreen);
		if (open) save(context, "utils_game_mode_switcher_without_op");
		context.getInput().releaseKey(GLFW_KEY_F3);
		context.waitTicks(5);
		if (onClient(context, mc -> mc.gui.screen() != null)) {
			context.getInput().pressKey(GLFW_KEY_ESCAPE);
			context.waitTicks(5);
		}
		return open;
	}

	/** Strongly red pixels inside a HUD element's bounds (GUI units, turned into screen pixels). */
	private static int red(BufferedImage image, int[] box, double scale) {
		int x0 = (int) Math.floor(box[0] * scale) - 4, y0 = (int) Math.floor(box[1] * scale) - 4;
		int x1 = (int) Math.ceil((box[0] + box[2]) * scale) + 4, y1 = (int) Math.ceil((box[1] + box[3]) * scale) + 4;
		int n = 0;
		for (int y = Math.max(0, y0); y < Math.min(image.getHeight(), y1); y++) {
			for (int x = Math.max(0, x0); x < Math.min(image.getWidth(), x1); x++) {
				int rgb = image.getRGB(x, y);
				int r = rgb >> 16 & 0xFF, g = rgb >> 8 & 0xFF, b = rgb & 0xFF;
				if (r > 190 && g < 120 && b < 120) n++;
			}
		}
		return n;
	}

	/** Pixels that differ clearly between two pictures of the same size. */
	private static int changed(BufferedImage a, BufferedImage b) {
		int n = 0;
		for (int y = 0; y < Math.min(a.getHeight(), b.getHeight()); y++) {
			for (int x = 0; x < Math.min(a.getWidth(), b.getWidth()); x++) {
				int p = a.getRGB(x, y), q = b.getRGB(x, y);
				int d = Math.abs((p >> 16 & 0xFF) - (q >> 16 & 0xFF)) + Math.abs((p >> 8 & 0xFF) - (q >> 8 & 0xFF)) + Math.abs((p & 0xFF) - (q & 0xFF));
				if (d > 40) n++;
			}
		}
		return n;
	}

	/** Takes a screenshot and, when the build asks for them, copies it beside the v3 notes. */
	private static Path save(ClientGameTestContext context, String name) {
		Path shot = context.takeScreenshot(name);
		String target = System.getProperty("snowball.v3screenshots", "");
		if (target.isBlank()) return shot;
		try {
			Path dir = Path.of(target);
			Files.createDirectories(dir);
			Files.copy(shot, dir.resolve(name + ".png"), StandardCopyOption.REPLACE_EXISTING);
		} catch (IOException e) {
			throw new UncheckedIOException("Could not copy the screenshot " + shot + " to " + target, e);
		}
		return shot;
	}

	private static BufferedImage read(Path path) {
		try {
			return ImageIO.read(path.toFile());
		} catch (IOException e) {
			throw new UncheckedIOException(e);
		}
	}
}
