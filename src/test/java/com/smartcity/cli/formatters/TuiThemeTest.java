package com.smartcity.cli.formatters;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class TuiThemeTest {

    @Test
    void exposesThePremiumPalette() {
        assertEquals("#0B1220", TuiTheme.CANVAS);
        assertEquals("#111C2E", TuiTheme.PANEL);
        assertEquals("#14243D", TuiTheme.HEADER);
        assertEquals("#101A2B", TuiTheme.FOOTER);
        assertEquals("#2A405C", TuiTheme.BORDER);
        assertEquals("#EAF2FF", TuiTheme.TEXT);
        assertEquals("#9FB3CC", TuiTheme.TEXT_SECONDARY);
        assertEquals("#6C86A4", TuiTheme.TEXT_MUTED);
        assertEquals("#38BDF8", TuiTheme.ACCENT);
        assertEquals("#34D399", TuiTheme.SUCCESS);
        assertEquals("#FBBF24", TuiTheme.WARNING);
        assertEquals("#FB7185", TuiTheme.ERROR);
        assertEquals("#60A5FA", TuiTheme.INFO);
        assertEquals("#F43F5E", TuiTheme.CRITICAL);
        assertEquals("#A78BFA", TuiTheme.VIOLET);
        assertEquals("#2DD4BF", TuiTheme.TEAL);
        assertEquals("#F59E0B", TuiTheme.AMBER);
    }

    @Test
    void disabledThemeReturnsPlainText() {
        TuiTheme theme = new TuiTheme(false);

        assertEquals("hello", theme.header("hello"));
        assertEquals("hello", theme.selected("hello"));
        assertEquals("", theme.enter());
        assertEquals("", theme.exit());
    }

    @Test
    void enabledThemeEmitsExactRgbSequences() {
        TuiTheme theme = new TuiTheme(true);

        assertTrue(theme.enter().contains("\u001B[38;2;11;18;32m"));
        assertTrue(theme.header("x").contains("\u001B[38;2;20;36;61m"));
        assertTrue(theme.selected("x").contains("\u001B[38;2;56;189;248m"));
        assertTrue(theme.successBadge("x").contains("\u001B[38;2;52;211;153m"));
        assertTrue(theme.critical("x").contains("\u001B[38;2;244;63;94m"));
        assertTrue(theme.violet("x").contains("\u001B[38;2;167;139;250m"));
    }
}
