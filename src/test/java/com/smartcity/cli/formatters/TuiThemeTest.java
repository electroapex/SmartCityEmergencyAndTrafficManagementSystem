package com.smartcity.cli.formatters;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class TuiThemeTest {

    @Test
    void exposesTheBlueFreePremiumPalette() {
        assertEquals("#0F1419", TuiTheme.CANVAS);
        assertEquals("#171E26", TuiTheme.PANEL);
        assertEquals("#1B2621", TuiTheme.HEADER);
        assertEquals("#141B22", TuiTheme.FOOTER);
        assertEquals("#33423C", TuiTheme.BORDER);
        assertEquals("#F2F6F3", TuiTheme.TEXT);
        assertEquals("#C4D1C8", TuiTheme.TEXT_SECONDARY);
        assertEquals("#8FA398", TuiTheme.TEXT_MUTED);
        assertEquals("#34D399", TuiTheme.ACCENT);
        assertEquals("#34D399", TuiTheme.SUCCESS);
        assertEquals("#FBBF24", TuiTheme.WARNING);
        assertEquals("#FB7185", TuiTheme.ERROR);
        assertEquals("#F43F5E", TuiTheme.CRITICAL);
        assertEquals("#C084FC", TuiTheme.VIOLET);
        assertEquals("#2DD4BF", TuiTheme.TEAL);
        assertEquals("#F59E0B", TuiTheme.AMBER);
        assertEquals("#A3E635", TuiTheme.LIME);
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

        assertTrue(theme.enter().contains("\u001B[38;2;15;20;25m"));
        assertTrue(theme.header("x").contains("\u001B[48;2;27;38;33m"));
        assertTrue(theme.selected("x").contains("\u001B[38;2;52;211;153m"));
        assertTrue(theme.selected("x").contains("\u001B[1m"));
        assertFalse(theme.selected("x").contains("\u001B[48;"));
        assertFalse(theme.highlight("x").contains("\u001B[48;"));
        assertTrue(theme.successBadge("x").contains("\u001B[38;2;52;211;153m"));
        assertTrue(theme.critical("x").contains("\u001B[38;2;244;63;94m"));
        assertTrue(theme.violet("x").contains("\u001B[38;2;192;132;252m"));
        assertTrue(theme.lime("x").contains("\u001B[38;2;163;230;53m"));
    }
}
