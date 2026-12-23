package com.smartcity.common.utilities;

import java.util.regex.Pattern;

/**
 * Measures and pads text while ignoring ANSI styling sequences.
 */
public final class TextWidth {

    private static final Pattern ANSI_ESCAPE = Pattern.compile("\u001B\\[[;\\d]*[ -/]*[@-~]");

    private TextWidth() {
    }

    public static int visibleLength(String text) {
        if (text == null) {
            return 0;
        }
        String plain = stripAnsi(text);
        return plain.codePointCount(0, plain.length());
    }

    public static String padRight(String text, int width) {
        int visible = visibleLength(text);
        if (visible >= width) {
            return text;
        }
        return text + " ".repeat(width - visible);
    }

    public static String stripAnsi(String text) {
        if (text == null) {
            return null;
        }
        return ANSI_ESCAPE.matcher(text).replaceAll("");
    }
}
