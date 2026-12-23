package com.smartcity.config;

import java.util.Locale;

/**
 * Controls when ANSI color output is used.
 */
public enum ColorMode {
    AUTO,
    ALWAYS,
    NEVER;

    public static ColorMode parse(String value) {
        if (value == null || value.isBlank()) {
            return AUTO;
        }
        try {
            return valueOf(value.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException exception) {
            throw new IllegalArgumentException(
                    "Unsupported color mode '" + value + "'. Expected one of: auto, always, never.", exception);
        }
    }
}
