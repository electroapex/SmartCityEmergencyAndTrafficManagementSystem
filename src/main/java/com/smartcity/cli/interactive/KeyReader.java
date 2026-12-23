package com.smartcity.cli.interactive;

import org.jline.utils.NonBlockingReader;

import java.io.IOException;
import java.io.Reader;

/**
 * Parses raw terminal input into {@link KeyStroke} values.
 *
 * <p>Handles ANSI arrow keys, Home/End, Page Up/Page Down, Enter, Tab,
 * Shift+Tab, Backspace, Escape and printable characters. It uses JLine's
 * {@link NonBlockingReader#read(long)} when available so that the bytes of an
 * arrow sequence are consumed together without race-prone {@code ready()}
 * polling.</p>
 */
public final class KeyReader {

    private static final int ESCAPE = 27;
    private static final int READ_EXPIRED = NonBlockingReader.READ_EXPIRED;
    private static final long ESCAPE_SEQUENCE_TIMEOUT_MS = 200;
    private static final long ESCAPE_BYTE_TIMEOUT_MS = 100;

    private KeyReader() {
    }

    public static KeyStroke read(Reader reader) throws IOException {
        return readCode(reader, -1);
    }

    /**
     * Reads one key from a JLine terminal reader, blocking until a key arrives.
     */
    public static KeyStroke read(NonBlockingReader reader) throws IOException {
        return readCode(reader, Long.MAX_VALUE);
    }

    private static KeyStroke readCode(Reader reader, long timeoutMs) throws IOException {
        int code = readNext(reader, timeoutMs);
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
        if (code == 3) {
            return KeyStroke.of(TerminalKey.INTERRUPT);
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
        int prefix = readNext(reader, ESCAPE_SEQUENCE_TIMEOUT_MS);
        if (prefix < 0 || (prefix != '[' && prefix != 'O')) {
            return KeyStroke.of(TerminalKey.ESCAPE);
        }
        int code = readNext(reader, ESCAPE_BYTE_TIMEOUT_MS);
        if (code < 0) {
            return KeyStroke.of(TerminalKey.ESCAPE);
        }
        return switch (code) {
            case 'A' -> KeyStroke.of(TerminalKey.UP);
            case 'B' -> KeyStroke.of(TerminalKey.DOWN);
            case 'C' -> KeyStroke.of(TerminalKey.RIGHT);
            case 'D' -> KeyStroke.of(TerminalKey.LEFT);
            case 'H' -> KeyStroke.of(TerminalKey.HOME);
            case 'F' -> KeyStroke.of(TerminalKey.END);
            case 'Z' -> KeyStroke.of(TerminalKey.SHIFT_TAB);
            case '1' -> readTildeSuffix(reader, TerminalKey.HOME);
            case '4' -> readTildeSuffix(reader, TerminalKey.END);
            case '5' -> readTildeSuffix(reader, TerminalKey.PAGE_UP);
            case '6' -> readTildeSuffix(reader, TerminalKey.PAGE_DOWN);
            default -> KeyStroke.of(TerminalKey.UNKNOWN);
        };
    }

    private static KeyStroke readTildeSuffix(Reader reader, TerminalKey key) throws IOException {
        return readNext(reader, ESCAPE_BYTE_TIMEOUT_MS) == '~'
                ? KeyStroke.of(key)
                : KeyStroke.of(TerminalKey.UNKNOWN);
    }

    private static int readNext(Reader reader, long timeoutMs) throws IOException {
        if (reader instanceof NonBlockingReader nonBlocking && timeoutMs > 0) {
            long timeout = timeoutMs == Long.MAX_VALUE ? -1 : timeoutMs;
            int value = nonBlocking.read(timeout);
            return value == READ_EXPIRED ? -1 : value;
        }
        if (timeoutMs < 0) {
            return reader.read();
        }
        long deadline = System.nanoTime() + timeoutMs * 1_000_000L;
        while (!reader.ready()) {
            if (System.nanoTime() >= deadline) {
                return -1;
            }
            try {
                Thread.sleep(5);
            } catch (InterruptedException exception) {
                Thread.currentThread().interrupt();
                return -1;
            }
        }
        return reader.read();
    }
}
