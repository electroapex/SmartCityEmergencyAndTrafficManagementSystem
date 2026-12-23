package com.smartcity.cli.interactive;

import java.io.IOException;
import java.io.Reader;

/**
 * Parses a raw terminal input stream into {@link KeyStroke} values.
 *
 * <p>Handles ANSI arrow keys, Home/End, Page Up/Page Down, Enter, Tab,
 * Backspace, Escape and printable characters.</p>
 */
public final class KeyReader {

    private static final int ESCAPE = 27;

    private KeyReader() {
    }

    public static KeyStroke read(Reader reader) throws IOException {
        int code = reader.read();
        if (code < 0) {
            return KeyStroke.of(TerminalKey.UNKNOWN);
        }
        if (code == ESCAPE) {
            return readEscapeSequence(reader);
        }
        if (code == '\r' || code == '\n') {
            return KeyStroke.of(TerminalKey.ENTER);
        }
        if (code == '\t') {
            return KeyStroke.of(TerminalKey.TAB);
        }
        if (code == 8 || code == 127) {
            return KeyStroke.of(TerminalKey.BACKSPACE);
        }
        if (Character.isISOControl(code)) {
            return KeyStroke.of(TerminalKey.UNKNOWN);
        }
        return KeyStroke.character((char) code);
    }

    private static KeyStroke readEscapeSequence(Reader reader) throws IOException {
        if (!reader.ready()) {
            return KeyStroke.of(TerminalKey.ESCAPE);
        }
        int prefix = reader.read();
        if (prefix != '[' && prefix != 'O') {
            return KeyStroke.of(TerminalKey.ESCAPE);
        }
        if (!reader.ready()) {
            return KeyStroke.of(TerminalKey.ESCAPE);
        }
        int code = reader.read();
        return switch (code) {
            case 'A' -> KeyStroke.of(TerminalKey.UP);
            case 'B' -> KeyStroke.of(TerminalKey.DOWN);
            case 'C' -> KeyStroke.of(TerminalKey.RIGHT);
            case 'D' -> KeyStroke.of(TerminalKey.LEFT);
            case 'H' -> KeyStroke.of(TerminalKey.HOME);
            case 'F' -> KeyStroke.of(TerminalKey.END);
            case '1' -> readTildeSuffix(reader, TerminalKey.HOME);
            case '4' -> readTildeSuffix(reader, TerminalKey.END);
            case '5' -> readTildeSuffix(reader, TerminalKey.PAGE_UP);
            case '6' -> readTildeSuffix(reader, TerminalKey.PAGE_DOWN);
            default -> KeyStroke.of(TerminalKey.UNKNOWN);
        };
    }

    private static KeyStroke readTildeSuffix(Reader reader, TerminalKey key) throws IOException {
        if (reader.ready() && reader.read() == '~') {
            return KeyStroke.of(key);
        }
        return KeyStroke.of(TerminalKey.UNKNOWN);
    }
}
