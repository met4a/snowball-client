package dev.snowballclient.client.module.qol;

import dev.snowballclient.client.module.Module;
import dev.snowballclient.client.module.ModuleCategory;
import dev.snowballclient.client.module.setting.BooleanSetting;
import dev.snowballclient.client.module.setting.NumberSetting;

/**
 * Small fixes and comforts for your own view, after ideas from BactroMod by Bactrosaurus
 * (codeberg.org/Bactrosaurus/bactromod, LGPL-3.0). Written for Snowball; none of its code is used.
 *
 * <p>Left out on purpose, as they would show you more than other players see: removing the fog of
 * water, lava, powder snow, blindness and darkness, and the carved pumpkin overlay. A brighter game
 * and a lower fire overlay are already Fullbright and Low Fire.
 */
public final class SnowballUtils extends Module {
	public final BooleanSetting mapWhileRowing = setting(new BooleanSetting("map_while_rowing", "Map while rowing",
			"Keep a held map up while you row a boat, instead of lowering it", true));
	public final BooleanSetting riptideShield = setting(new BooleanSetting("riptide_shield", "Shield during Riptide",
			"A shield in your other hand stays in place during a Riptide spin, instead of spinning into view", true));
	public final BooleanSetting steadyNightVision = setting(new BooleanSetting("steady_night_vision", "Steady night vision",
			"No flicker in the last ten seconds of night vision", true));
	public final NumberSetting shieldHeight = setting(new NumberSetting("shield_height", "Shield height",
			"How high a shield sits in your view; lower shows more of the screen", 100, 50, 100, 5).unit("%"));
	public final NumberSetting itemSize = setting(new NumberSetting("item_size", "Held item size",
			"The size of what you hold, in your own view only", 100, 50, 150, 5).unit("%"));
	public final BooleanSetting switcherWithoutOp = setting(new BooleanSetting("switcher_without_op", "F3+F4 without operator",
			"Open the game mode switcher on servers that let you change game mode without operator status. The server still decides", false));

	public SnowballUtils() {
		super("snowball_utils", "Snowball Utils", "Small fixes for your view: map while rowing, shield during Riptide and more",
				ModuleCategory.QOL, true);
	}

	public boolean mapWhileRowing() {
		return isEnabled() && mapWhileRowing.isOn();
	}

	public boolean riptideShield() {
		return isEnabled() && riptideShield.isOn();
	}

	public boolean steadyNightVision() {
		return isEnabled() && steadyNightVision.isOn();
	}

	public boolean switcherWithoutOp() {
		return isEnabled() && switcherWithoutOp.isOn();
	}

	/** How far down a held shield moves, in the hand's own units; 0 leaves it where the game puts it. */
	public float shieldDrop() {
		return isEnabled() ? (1f - shieldHeight.floatValue() / 100f) * 0.6f : 0f;
	}

	/** The scale of held items in first person; 1 is the game's own size. */
	public float itemScale() {
		return isEnabled() ? itemSize.floatValue() / 100f : 1f;
	}
}
