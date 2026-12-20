package dev.snowballclient.client.ui;

/**
 * Something in a view that can be reached without a mouse. The screen showing the view hands these to
 * Minecraft, so Tab, the arrow keys, controller mods and the narrator treat them like its own buttons.
 */
public interface Target {
	int x();

	int y();

	int width();

	int height();

	/** What the narrator calls it. */
	String label();

	/** What else the narrator says: what it does, or why it cannot be used. Null for nothing. */
	default String hint() {
		return null;
	}

	/** Whether it is on screen, and so can be focused. */
	default boolean visible() {
		return true;
	}

	boolean hovered();

	boolean focused();

	void focus(boolean focused);

	void press();

	/** A key pressed while it has the focus; false leaves the key to move the focus on. */
	default boolean key(int key) {
		return false;
	}
}
