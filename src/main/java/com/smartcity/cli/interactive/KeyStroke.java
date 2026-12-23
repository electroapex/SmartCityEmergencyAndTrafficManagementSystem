package com.smartcity.cli.interactive;

import java.util.Objects;

/**
 * One key press: either a special key or a printable character.
 */
public record KeyStroke(TerminalKey key, char character) {

    public KeyStroke {
        Objects.requireNonNull(key, "key");
    }

    public static KeyStroke of(TerminalKey key) {
        return new KeyStroke(key, '\0');
    }

    public static KeyStroke character(char character) {
        return new KeyStroke(TerminalKey.CHARACTER, character);
    }
}
