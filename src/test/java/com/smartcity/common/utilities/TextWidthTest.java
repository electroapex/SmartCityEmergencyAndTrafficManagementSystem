package com.smartcity.common.utilities;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class TextWidthTest {

    @Test
    void padsToVisibleWidth() {
        assertEquals("ab  ", TextWidth.padRight("ab", 4));
    }

    @Test
    void ignoresAnsiWhenPadding() {
        AnsiStyle style = new AnsiStyle(true);
        String padded = TextWidth.padRight(style.green("ab"), 4);

        assertEquals(4, TextWidth.visibleLength(padded));
    }

    @Test
    void truncatesPlainText() {
        assertEquals("ab…", TextWidth.truncate("abcdef", 3));
    }

    @Test
    void truncatesAnsiTextWithoutBreakingSequences() {
        AnsiStyle style = new AnsiStyle(true);
        String truncated = TextWidth.truncate(style.green("abcdef"), 3);

        assertEquals(3, TextWidth.visibleLength(truncated));
        assertTrue(truncated.startsWith("\u001B[32m"));
        assertTrue(TextWidth.stripAnsi(truncated).contains("ab…"));
    }

    @Test
    void returnsEmptyForNonPositiveWidth() {
        assertEquals("", TextWidth.truncate("abc", 0));
    }
}
