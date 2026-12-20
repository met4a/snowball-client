package dev.snowballclient.client.perf.text;

import net.minecraft.text.Text;

import java.util.List;

/** One line of a sign, broken to the sign's width and turned into what is drawn. */
public final class FittedLine {
	private Text text;
	private int fontVersion;
	/** What the game's own line breaking gave. */
	public List<Text> lines;
	/** The first of those with its colour codes, once it has been needed. */
	public String drawn;

	/** Signs get a new text object whenever they change, so the same object means the same words. */
	public boolean isFor(Text text) {
		return this.text == text && fontVersion == TextLists.version();
	}

	public void set(Text text, List<Text> lines) {
		this.text = text;
		this.lines = lines;
		fontVersion = TextLists.version();
		drawn = null;
	}

	/** Implemented by every sign. */
	public interface Holder {
		/** @param text one of the sign's four lines */
		FittedLine snowball$fitted(Text text);
	}
}
