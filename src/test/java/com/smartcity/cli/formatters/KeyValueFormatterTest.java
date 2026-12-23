package com.smartcity.cli.formatters;

import com.smartcity.common.utilities.AnsiStyle;
import com.smartcity.common.utilities.TextWidth;
import org.junit.jupiter.api.Test;

import java.util.LinkedHashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;

class KeyValueFormatterTest {

    private static final String NEW_LINE = System.lineSeparator();

    @Test
    void alignsValuesAndPreservesOrder() {
        Map<String, String> values = new LinkedHashMap<>();
        values.put("Name", "Alpha");
        values.put("Version", "1.0");

        String rendered = new KeyValueFormatter(new AnsiStyle(false)).format(values);

        assertEquals("Name:    Alpha" + NEW_LINE + "Version: 1.0" + NEW_LINE, rendered);
    }

    @Test
    void emptyMapRendersNothing() {
        assertEquals("", new KeyValueFormatter(new AnsiStyle(false)).format(Map.of()));
    }

    @Test
    void stylingDoesNotChangeVisibleText() {
        Map<String, String> values = new LinkedHashMap<>();
        values.put("Status", "UP");

        String colored = new KeyValueFormatter(new AnsiStyle(true)).format(values);

        assertEquals("Status: UP" + NEW_LINE, TextWidth.stripAnsi(colored));
    }
}
