package com.smartcity.cli.formatters;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class EmptyResultFormatterTest {

    private static final String NEW_LINE = System.lineSeparator();

    @Test
    void formatsTheSubject() {
        assertEquals("No roads found." + NEW_LINE, EmptyResultFormatter.format("roads"));
    }

    @Test
    void fallsBackForABlankSubject() {
        assertEquals("No results found." + NEW_LINE, EmptyResultFormatter.format("  "));
    }
}
