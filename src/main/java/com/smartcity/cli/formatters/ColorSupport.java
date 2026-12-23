package com.smartcity.cli.formatters;

import com.smartcity.config.ColorMode;

/**
 * Decides whether ANSI colors are safe to emit.
 */
public final class ColorSupport {

    private ColorSupport() {
    }

    public static boolean isColorEnabled(ColorMode mode) {
        return switch (mode) {
            case ALWAYS -> true;
            case NEVER -> false;
            case AUTO -> autoDetect();
        };
    }

    private static boolean autoDetect() {
        if (System.getenv("NO_COLOR") != null) {
            return false;
        }
        String term = System.getenv("TERM");
        if (term == null || term.isBlank() || "dumb".equalsIgnoreCase(term)) {
            return false;
        }
        return System.console() != null;
    }
}
