package dev.snowballclient.client.module.render;

import dev.snowballclient.client.gui.snowglass.SnowglassTokens;
import dev.snowballclient.client.gui.theme.Theme;
import dev.snowballclient.client.hud.HudModule;
import dev.snowballclient.client.module.ModuleCategory;
import dev.snowballclient.client.module.setting.BooleanSetting;
import dev.snowballclient.client.module.setting.ChoiceSetting;
import dev.snowballclient.client.module.setting.NumberSetting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;

import java.util.List;

/** Your own armour and held item with durability: as a list, or as a row or column of slots. */
public final class ArmorHud extends HudModule {
	private static final EquipmentSlot[] SLOTS = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET, EquipmentSlot.MAINHAND};
	/** Minecraft's own outlines for an empty armour slot, drawn faintly where a piece is missing. */
	private static final Identifier[] EMPTY = {
			Identifier.withDefaultNamespace("container/slot/helmet"),
			Identifier.withDefaultNamespace("container/slot/chestplate"),
			Identifier.withDefaultNamespace("container/slot/leggings"),
			Identifier.withDefaultNamespace("container/slot/boots"),
	};
	private static final int ROW = 18;
	/** A slot is a 16 pixel item with a pixel of padding and a pixel of frame on every side. */
	private static final int SLOT = 20;
	private static final int GAP = 2;
	private static final String WARNING = "!!!";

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

	private int visibleRows(Minecraft mc) {
		if (mc.player == null) return 0;
		int n = 0;
		for (int i = 0; i < SLOTS.length; i++) {
			if (i == 4 && !showHeld.isOn()) continue;
			if (!mc.player.getItemBySlot(SLOTS[i]).isEmpty()) n++;
		}
		return n;
	}

	/**
	 * The slots drawn in a slot layout: all four armour slots, empty ones as an outline, then the held
	 * item if there is one. Nothing at all while nothing is worn or held.
	 */
	private int slotCount(Minecraft mc) {
		if (visibleRows(mc) == 0) return 0;
		return showHeld.isOn() && !mc.player.getMainHandItem().isEmpty() ? 5 : 4;
	}

	@Override
	protected int contentWidth(Minecraft mc) {
		if (slots()) {
			int n = slotCount(mc);
			if (n == 0) return 0;
			if (across()) return n * SLOT + (n - 1) * GAP;
			return SLOT + (warn.isOn() ? 2 + mc.font.width(WARNING) : 0);
		}
		return visibleRows(mc) == 0 ? 0 : ("none".equals(durability.get()) ? 20 : 20 + mc.font.width("100%") + 6);
	}

	@Override
	protected int contentHeight(Minecraft mc) {
		if (slots()) {
			int n = slotCount(mc);
			if (n == 0) return 0;
			if (across()) return SLOT + (warn.isOn() ? mc.font.lineHeight + 1 : 0);
			return n * SLOT + (n - 1) * GAP;
		}
		return visibleRows(mc) * ROW + 2;
	}

	@Override
	protected void renderContent(GuiGraphicsExtractor g, Minecraft mc, Theme theme, int width, int height) {
		if (slots()) {
			renderSlots(g, mc);
			return;
		}
		int y = 1;
		for (int i = 0; i < SLOTS.length; i++) {
			if (i == 4 && !showHeld.isOn()) continue;
			ItemStack stack = mc.player.getItemBySlot(SLOTS[i]);
			if (stack.isEmpty()) continue;
			// No item decorations: the durability is the number and the bar beside it, not a second bar under the icon.
			g.item(stack, 2, y);
			String text = durabilityText(stack);
			if (text != null) {
				boolean bar = stack.isDamageableItem();
				g.text(mc.font, text, 21, bar ? y + 3 : y + 5, durabilityColor(stack, theme), true);
				if (bar) {
					// How much is left as a bar under the number: green while healthy, then amber, then red.
					float f = 1f - (float) stack.getDamageValue() / stack.getMaxDamage();
					int barW = width - 21 - 5;
					g.fill(21, y + 13, 21 + barW, y + 15, 0x24FFFFFF);
					g.fill(21, y + 13, 21 + Math.max(1, Math.round(barW * f)), y + 15, levelColour(f));
				}
			}
			y += ROW;
		}
	}

	private void renderSlots(GuiGraphicsExtractor g, Minecraft mc) {
		int n = slotCount(mc);
		// Across: the warnings sit in a line above the slots. Down: beside them.
		int top = across() && warn.isOn() ? mc.font.lineHeight + 1 : 0;
		for (int i = 0; i < n; i++) {
			ItemStack stack = mc.player.getItemBySlot(SLOTS[i]);
			int x = across() ? i * (SLOT + GAP) : 0;
			int y = across() ? top : i * (SLOT + GAP);
			boolean low = warn.isOn() && nearlyBroken(stack);
			slot(g, mc, x, y, stack, i < EMPTY.length ? EMPTY[i] : null, low);
			if (!low) continue;
			if (across()) g.text(mc.font, WARNING, x + (SLOT - mc.font.width(WARNING)) / 2, 0, SnowglassTokens.DANGER, true);
			else g.text(mc.font, WARNING, SLOT + 2, y + (SLOT - mc.font.lineHeight) / 2 + 1, SnowglassTokens.DANGER, true);
		}
	}

	private static void slot(GuiGraphicsExtractor g, Minecraft mc, int x, int y, ItemStack stack, Identifier empty, boolean low) {
		g.fill(x + 1, y + 1, x + SLOT - 1, y + SLOT - 1, 0x55000000);
		int frame = low ? SnowglassTokens.DANGER : 0x47FFFFFF;
		g.fill(x, y, x + SLOT, y + 1, frame);
		g.fill(x, y + SLOT - 1, x + SLOT, y + SLOT, frame);
		g.fill(x, y + 1, x + 1, y + SLOT - 1, frame);
		g.fill(x + SLOT - 1, y + 1, x + SLOT, y + SLOT - 1, frame);
		if (stack.isEmpty()) {
			if (empty != null) g.blitSprite(RenderPipelines.GUI_TEXTURED, empty, x + 2, y + 2, 16, 16, 0x59FFFFFF);
			return;
		}
		g.item(stack, x + 2, y + 2);
		if (stack.isDamageableItem()) {
			// How much is left, under the item: green while healthy, then amber, then red.
			float f = 1f - (float) stack.getDamageValue() / stack.getMaxDamage();
			g.fill(x + 3, y + 15, x + SLOT - 3, y + 17, 0xB0000000);
			g.fill(x + 3, y + 15, x + 3 + Math.max(1, Math.round((SLOT - 6) * f)), y + 16, levelColour(f));
		} else if (stack.getCount() > 1) {
			String count = String.valueOf(stack.getCount());
			g.text(mc.font, count, x + SLOT - 1 - mc.font.width(count), y + SLOT - 1 - mc.font.lineHeight + 1, 0xFFFFFFFF, true);
		}
	}

	private boolean nearlyBroken(ItemStack stack) {
		if (stack.isEmpty() || !stack.isDamageableItem()) return false;
		int remaining = stack.getMaxDamage() - stack.getDamageValue();
		return remaining * 100f / stack.getMaxDamage() < warnAt.floatValue();
	}

	private String durabilityText(ItemStack stack) {
		if ("none".equals(durability.get())) return null;
		if (!stack.isDamageableItem()) return stack.getCount() > 1 ? String.valueOf(stack.getCount()) : "";
		int remaining = stack.getMaxDamage() - stack.getDamageValue();
		return "value".equals(durability.get()) ? String.valueOf(remaining) : Math.round(100f * remaining / stack.getMaxDamage()) + "%";
	}

	private static int durabilityColor(ItemStack stack, Theme theme) {
		if (!stack.isDamageableItem()) return theme.text();
		float f = 1f - (float) stack.getDamageValue() / stack.getMaxDamage();
		// Colour is paired with the numeric value, so the information is never colour-only.
		return levelColour(f);
	}

	/** Green above half, amber down to a fifth, red below; always shown with the number, so never colour alone. */
	private static int levelColour(float f) {
		return f > 0.5f ? SnowglassTokens.SUCCESS : f > 0.2f ? SnowglassTokens.WARNING : SnowglassTokens.DANGER;
	}
}
