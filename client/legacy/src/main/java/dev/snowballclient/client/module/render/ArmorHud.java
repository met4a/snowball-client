package dev.snowballclient.client.module.render;

import dev.snowballclient.client.gui.theme.Theme;
import dev.snowballclient.client.hud.HudModule;
import dev.snowballclient.client.module.ModuleCategory;
import dev.snowballclient.client.module.setting.BooleanSetting;
import dev.snowballclient.client.module.setting.ChoiceSetting;
import dev.snowballclient.client.module.setting.NumberSetting;
import dev.snowballclient.client.platform.LegacyItems;
import dev.snowballclient.client.ui.Canvas;
import net.minecraft.client.MinecraftClient;
import net.minecraft.item.ItemStack;

import java.util.List;

/** Your own armour and held item with durability: as a list, or as a row or column of slots. */
public final class ArmorHud extends HudModule {
	private static final int ROW = 18;
	/** A slot is a 16 pixel item with a pixel of padding and a pixel of frame on every side. */
	private static final int SLOT = 20;
	private static final int GAP = 2;
	private static final String WARNING = "!!!";
	private static final int DANGER = 0xFFFF5C5C;

	public final ChoiceSetting layout = setting(new ChoiceSetting("layout", "Layout",
			"List: each piece with its durability beside it. Slots: framed slots with a bar under each item, down or across",
			"list", List.of("list", "slots_vertical", "slots_horizontal")));
	public final ChoiceSetting durability = setting(new ChoiceSetting("durability", "Durability text", "The number beside each piece, in the list layout", "percent", List.of("percent", "value", "none")));
	public final BooleanSetting showHeld = setting(new BooleanSetting("show_held", "Include held item", "", true));
	public final BooleanSetting warn = setting(new BooleanSetting("low_warning", "Nearly broken warning",
			"A red !!! beside a slot whose item is nearly broken, in the slot layouts", true));
	public final NumberSetting warnAt = setting(new NumberSetting("warn_at", "Warn below", "How much durability is left when the warning shows", 10, 5, 50, 5).unit("%"));

	public ArmorHud() {
		super("armor_hud", "Armor HUD", "Shows armour and durability", ModuleCategory.PVP, 1.0, 0.62);
	}

	private boolean slots() {
		return layout.get().startsWith("slots");
	}

	private boolean across() {
		return "slots_horizontal".equals(layout.get());
	}

	/** Helmet first, then chestplate, leggings, boots and finally the held item. */
	private ItemStack[] pieces() {
		MinecraftClient client = MinecraftClient.getInstance();
		if (client.player == null) return new ItemStack[0];
		ItemStack[] armor = client.player.inventory.armor;
		ItemStack[] out = new ItemStack[5];
		for (int i = 0; i < 4; i++) out[i] = armor[3 - i];
		out[4] = showHeld.isOn() ? client.player.inventory.getMainHandStack() : null;
		return out;
	}

	private int visibleRows() {
		int n = 0;
		for (ItemStack stack : pieces()) {
			if (stack != null) n++;
		}
		return n;
	}

	/**
	 * The slots drawn in a slot layout: all four armour slots, empty ones as an empty frame, then the
	 * held item if there is one. Nothing at all while nothing is worn or held.
	 */
	private int slotCount() {
		ItemStack[] pieces = pieces();
		if (visibleRows() == 0) return 0;
		return pieces[4] != null ? 5 : 4;
	}

	@Override
	protected int contentWidth(Canvas c) {
		if (slots()) {
			int n = slotCount();
			if (n == 0) return 0;
			if (across()) return n * SLOT + (n - 1) * GAP;
			return SLOT + (warn.isOn() ? 2 + c.textWidth(WARNING) : 0);
		}
		if (visibleRows() == 0) return 0;
		return "none".equals(durability.get()) ? 20 : 20 + c.textWidth("100%") + 4;
	}

	@Override
	protected int contentHeight(Canvas c) {
		if (slots()) {
			int n = slotCount();
			if (n == 0) return 0;
			if (across()) return SLOT + (warn.isOn() ? c.lineHeight() + 1 : 0);
			return n * SLOT + (n - 1) * GAP;
		}
		return visibleRows() * ROW + 2;
	}

	@Override
	protected void renderContent(Canvas c, Theme theme, int width, int height) {
		if (slots()) {
			renderSlots(c);
			return;
		}
		int y = 1;
		for (ItemStack stack : pieces()) {
			if (stack == null) continue;
			LegacyItems.draw(stack, 2, y);
			String text = durabilityText(stack);
			if (text != null) c.drawText(text, 21, y + 5, durabilityColor(stack, theme), true);
			y += ROW;
		}
	}

	private void renderSlots(Canvas c) {
		ItemStack[] pieces = pieces();
		int n = slotCount();
		// Across: the warnings sit in a line above the slots. Down: beside them.
		int top = across() && warn.isOn() ? c.lineHeight() + 1 : 0;
		for (int i = 0; i < n; i++) {
			ItemStack stack = pieces[i];
			int x = across() ? i * (SLOT + GAP) : 0;
			int y = across() ? top : i * (SLOT + GAP);
			boolean low = warn.isOn() && nearlyBroken(stack);
			int frame = low ? DANGER : stack == null ? 0x24FFFFFF : 0x47FFFFFF;
			c.fill(x + 1, y + 1, x + SLOT - 1, y + SLOT - 1, 0x55000000);
			c.fill(x, y, x + SLOT, y + 1, frame);
			c.fill(x, y + SLOT - 1, x + SLOT, y + SLOT, frame);
			c.fill(x, y + 1, x + 1, y + SLOT - 1, frame);
			c.fill(x + SLOT - 1, y + 1, x + SLOT, y + SLOT - 1, frame);
			// Minecraft's own durability bar and stack count come with the item.
			if (stack != null) LegacyItems.draw(stack, x + 2, y + 2);
			if (!low) continue;
			if (across()) c.drawText(WARNING, x + (SLOT - c.textWidth(WARNING)) / 2, 0, DANGER, true);
			else c.drawText(WARNING, SLOT + 2, y + (SLOT - c.lineHeight()) / 2 + 1, DANGER, true);
		}
	}

	private boolean nearlyBroken(ItemStack stack) {
		if (stack == null || !stack.isDamageable()) return false;
		int remaining = stack.getMaxDamage() - stack.getDamage();
		return remaining * 100f / stack.getMaxDamage() < warnAt.floatValue();
	}

	private String durabilityText(ItemStack stack) {
		if ("none".equals(durability.get())) return null;
		if (!stack.isDamageable()) return stack.count > 1 ? String.valueOf(stack.count) : "";
		int remaining = stack.getMaxDamage() - stack.getDamage();
		return "value".equals(durability.get()) ? String.valueOf(remaining) : Math.round(100f * remaining / stack.getMaxDamage()) + "%";
	}

	private static int durabilityColor(ItemStack stack, Theme theme) {
		if (!stack.isDamageable()) return theme.text();
		float left = 1f - (float) stack.getDamage() / stack.getMaxDamage();
		// Colour is paired with the numeric value, so the information is never colour-only.
		return left > 0.5f ? theme.text() : left > 0.2f ? 0xFFFFD166 : 0xFFFF5C5C;
	}
}
