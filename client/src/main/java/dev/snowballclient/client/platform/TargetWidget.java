package dev.snowballclient.client.platform;

import dev.snowballclient.client.ui.Target;
import net.minecraft.client.gui.ComponentPath;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.narration.NarratableEntry;
import net.minecraft.client.gui.narration.NarratedElementType;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.gui.navigation.FocusNavigationEvent;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.network.chat.Component;

/** A {@link Target} as Minecraft's screens know it. It draws nothing and leaves the mouse to the view. */
final class TargetWidget implements GuiEventListener, NarratableEntry {
	private final Target target;

	TargetWidget(Target target) {
		this.target = target;
	}

	@Override
	public ComponentPath nextFocusPath(FocusNavigationEvent event) {
		return target.visible() && !target.focused() ? ComponentPath.leaf(this) : null;
	}

	@Override
	public ScreenRectangle getRectangle() {
		return new ScreenRectangle(target.x(), target.y(), target.width(), target.height());
	}

	@Override
	public void setFocused(boolean focused) {
		target.focus(focused);
	}

	@Override
	public boolean isFocused() {
		return target.focused();
	}

	@Override
	public boolean keyPressed(KeyEvent event) {
		if (target.key(event.key())) return true;
		if (!event.isSelection()) return false;
		target.press();
		return true;
	}

	@Override
	public NarrationPriority narrationPriority() {
		if (target.focused()) return NarrationPriority.FOCUSED;
		return target.hovered() ? NarrationPriority.HOVERED : NarrationPriority.NONE;
	}

	@Override
	public void updateNarration(NarrationElementOutput output) {
		output.add(NarratedElementType.TITLE, Component.literal(target.label()));
		if (target.hint() != null) output.add(NarratedElementType.USAGE, Component.literal(target.hint()));
	}
}
