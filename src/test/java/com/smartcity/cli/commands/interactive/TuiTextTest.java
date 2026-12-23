package com.smartcity.cli.commands.interactive;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class TuiTextTest {

    @Test
    void wrapsAtWordBoundaries() {
        assertEquals(List.of("hello world", "  again"), TuiText.wrap("hello world again", 12));
    }

    @Test
    void preservesIndentation() {
        assertEquals(List.of("  - one", "  - two"), TuiText.wrapAll(List.of("  - one", "  - two"), 20));
    }

    @Test
    void handlesEmptyLines() {
        assertEquals(List.of(""), TuiText.wrap("", 10));
    }

    @Test
    void neverExceedsTheWidthForLongWords() {
        for (String line : TuiText.wrap("abcdefghijklmnop", 5)) {
            assertTrue(line.length() <= 5, line);
        }
    }
}
