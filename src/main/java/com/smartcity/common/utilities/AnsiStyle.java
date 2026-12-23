package com.smartcity.common.utilities;

/**
 * Minimal ANSI styling helper. Styling is disabled automatically when the
 * output is not a color-capable terminal, so callers never have to branch on
 * terminal capability.
 */
public final class AnsiStyle {

    private static final String ESCAPE = "\u001B[";
    private static final String RESET = ESCAPE + "0m";

    private final boolean enabled;

    public AnsiStyle(boolean enabled) {
        this.enabled = enabled;
    }

    public boolean enabled() {
        return enabled;
    }

    public String bold(String text) {
        return wrap(text, "1");
    }

    public String dim(String text) {
        return wrap(text, "2");
    }

    public String red(String text) {
        return wrap(text, "31");
    }

    public String green(String text) {
        return wrap(text, "32");
    }

    public String yellow(String text) {
        return wrap(text, "33");
    }

    public String magenta(String text) {
        return wrap(text, "35");
    }

    public String cyan(String text) {
        return wrap(text, "36");
    }

    private String wrap(String text, String code) {
        if (!enabled || text == null || text.isEmpty()) {
            return text;
        }
        return ESCAPE + code + "m" + text + RESET;
    }
}
