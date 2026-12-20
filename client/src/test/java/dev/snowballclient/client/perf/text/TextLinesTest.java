package dev.snowballclient.client.perf.text;

import net.minecraft.ChatFormatting;
import net.minecraft.client.resources.language.FormattedBidiReorder;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.network.chat.Style;
import net.minecraft.util.FormattedCharSequence;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;

/** The shortcut must give exactly what Minecraft's own reordering gives: same characters, order, positions and styles. */
class TextLinesTest {
	private record Drawn(int position, Style style, int codepoint) {
	}

	private static List<Drawn> drawn(FormattedCharSequence sequence) {
		List<Drawn> out = new ArrayList<>();
		sequence.accept((position, style, codepoint) -> out.add(new Drawn(position, style, codepoint)));
		return out;
	}

	private static void sameAsVanilla(FormattedText text) {
		FormattedCharSequence line = new TextLines().line(text);
		assertNotNull(line, text.getString());
		assertEquals(drawn(FormattedBidiReorder.reorder(text, false)), drawn(line), text.getString());
	}

	@Test
	void plainAndColouredTextMatchesVanilla() {
		for (String text : List.of("", "FPS 544", "§aGreen §lbold §rplain", "a§", "§", "§z?", "§a§b§c", "x: -12.5 (N) [3/4]", "• café – ’quote’ →", "line\nbreak")) {
			sameAsVanilla(FormattedText.of(text));
		}
	}

	@Test
	void componentsMatchVanilla() {
		sameAsVanilla(Component.literal("Kills: ").withStyle(ChatFormatting.GRAY).append(Component.literal("12").withStyle(ChatFormatting.RED)));
		sameAsVanilla(Component.literal("one").append(" two").append(Component.literal(" three").withStyle(ChatFormatting.UNDERLINE)));
		sameAsVanilla(Component.literal("§cold code").append(Component.literal(" then style").withStyle(ChatFormatting.BLUE)));
	}

	@Test
	void randomLeftToRightTextMatchesVanilla() {
		Random random = new Random(26);
		String letters = "abcXYZ 0189.,:;!?()[]<>/%+-§§§kclnor\tñßЖ中あ—";
		for (int i = 0; i < 3000; i++) {
			StringBuilder text = new StringBuilder();
			for (int n = random.nextInt(24); n > 0; n--) text.append(letters.charAt(random.nextInt(letters.length())));
			sameAsVanilla(FormattedText.of(text.toString()));
		}
	}

	@Test
	void everyCharacterCalledLeftToRightMatchesVanilla() {
		for (char c = 1; c < Character.MAX_VALUE; c++) {
			if (TextLines.leftToRight(c)) sameAsVanilla(FormattedText.of("a1" + c + " (2b"));
		}
	}

	@Test
	void leavesRightToLeftTextToVanilla() {
		for (String text : List.of("שלום", "abc مرحبا", "\u202Eabc", "\uFEFB", "\uD83A\uDD00")) {
			assertNull(new TextLines().line(FormattedText.of(text)), text);
		}
		assertNull(TextLines.of(FormattedText.of("abc"), true));
	}

	@Test
	void theSameContentIsTheSameLine() {
		TextLines lines = new TextLines();
		FormattedCharSequence first = lines.line(FormattedText.of("FPS " + 120));
		assertSame(first, lines.line(FormattedText.of("FPS " + 120)));
		assertNotSame(first, lines.line(Component.literal("FPS 120").withStyle(ChatFormatting.RED)));
	}

	@Test
	void linesNotUsedForLongAreDropped() {
		TextLines lines = new TextLines();
		FormattedCharSequence kept = lines.line(FormattedText.of("kept"));
		FormattedCharSequence dropped = lines.line(FormattedText.of("dropped"));
		for (int i = 0; i < TextLines.GENERATION * 3; i++) {
			lines.line(FormattedText.of("other " + i));
			if (i % 100 == 0) assertSame(kept, lines.line(FormattedText.of("kept")));
		}
		assertNotSame(dropped, lines.line(FormattedText.of("dropped")));
	}
}
