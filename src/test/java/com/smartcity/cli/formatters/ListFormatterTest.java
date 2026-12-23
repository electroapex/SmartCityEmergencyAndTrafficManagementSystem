package com.smartcity.cli.formatters;

import com.smartcity.common.utilities.AnsiStyle;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

class ListFormatterTest {

    private static final String NEW_LINE = System.lineSeparator();
    private final ListFormatter formatter = new ListFormatter(new AnsiStyle(false));

    @Test
    void formatsBullets() {
        assertEquals(
                "  - alpha" + NEW_LINE + "  - beta" + NEW_LINE,
                formatter.format(List.of("alpha", "beta"), "items"));
    }

    @Test
    void formatsNumberedItems() {
        assertEquals(
                "  1. alpha" + NEW_LINE + "  2. beta" + NEW_LINE,
                formatter.formatNumbered(List.of("alpha", "beta"), "items"));
    }

    @Test
    void rendersTheEmptyMessage() {
        assertEquals("No hospitals found." + NEW_LINE, formatter.format(List.of(), "hospitals"));
    }
}
