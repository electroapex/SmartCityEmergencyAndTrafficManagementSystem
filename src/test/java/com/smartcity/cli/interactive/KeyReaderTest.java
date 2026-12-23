package com.smartcity.cli.interactive;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.StringReader;

import static org.junit.jupiter.api.Assertions.assertEquals;

class KeyReaderTest {

    @Test
    void readsArrowKeys() throws IOException {
        assertEquals(TerminalKey.UP, read("\u001B[A").key());
        assertEquals(TerminalKey.DOWN, read("\u001B[B").key());
        assertEquals(TerminalKey.RIGHT, read("\u001B[C").key());
        assertEquals(TerminalKey.LEFT, read("\u001B[D").key());
    }

    @Test
    void readsNavigationAndControlKeys() throws IOException {
        assertEquals(TerminalKey.HOME, read("\u001B[H").key());
        assertEquals(TerminalKey.END, read("\u001B[F").key());
        assertEquals(TerminalKey.PAGE_UP, read("\u001B[5~").key());
        assertEquals(TerminalKey.PAGE_DOWN, read("\u001B[6~").key());
        assertEquals(TerminalKey.ENTER, read("\r").key());
        assertEquals(TerminalKey.TAB, read("\t").key());
        assertEquals(TerminalKey.SHIFT_TAB, read("\u001B[Z").key());
        assertEquals(TerminalKey.INTERRUPT, read("\u0003").key());
        assertEquals(TerminalKey.BACKSPACE, read("\u007F").key());
    }

    @Test
    void readsPrintableCharacters() throws IOException {
        KeyStroke stroke = read("a");

        assertEquals(TerminalKey.CHARACTER, stroke.key());
        assertEquals('a', stroke.character());
    }

    @Test
    void readsLoneEscape() throws IOException {
        assertEquals(TerminalKey.ESCAPE, read("\u001B").key());
    }

    @Test
    void readsArrowKeysWithoutRelyingOnReady() throws IOException {
        assertEquals(TerminalKey.UP, read("\u001B[A").key());
        assertEquals(TerminalKey.DOWN, read("\u001B[B").key());
        assertEquals(TerminalKey.RIGHT, read("\u001B[C").key());
        assertEquals(TerminalKey.LEFT, read("\u001B[D").key());
    }

    private static KeyStroke read(String input) throws IOException {
        return KeyReader.read(new StringReader(input));
    }
}
