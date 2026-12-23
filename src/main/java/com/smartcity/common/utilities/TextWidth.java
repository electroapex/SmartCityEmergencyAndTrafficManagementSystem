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

    /**
     * Truncates to a visible width, preserving ANSI sequences and appending an
     * ellipsis. A reset sequence is added when styling was left open.
     */
    public static String truncate(String text, int width) {
        if (text == null || width <= 0) {
            return "";
        }
        if (visibleLength(text) <= width) {
            return text;
        }
        if (width == 1) {
            return "…";
        }

        int target = width - 1;
        int visible = 0;
        int index = 0;
        boolean sawAnsi = false;
        StringBuilder truncated = new StringBuilder();

        while (index < text.length() && visible < target) {
            char current = text.charAt(index);
            if (current == '\u001B' && index + 1 < text.length() && text.charAt(index + 1) == '[') {
                int end = index + 2;
                while (end < text.length()
                        && !(text.charAt(end) >= '@' && text.charAt(end) <= '~')) {
                    end++;
                }
                if (end < text.length()) {
                    end++;
                }
                truncated.append(text, index, end);
                sawAnsi = true;
                index = end;
            } else {
                int codePoint = text.codePointAt(index);
                truncated.appendCodePoint(codePoint);
                index += Character.charCount(codePoint);
                visible++;
            }
        }
        if (sawAnsi) {
            truncated.append("\u001B[0m");
        }
        return truncated.append('…').toString();
    }

    public static String stripAnsi(String text) {
        if (text == null) {
            return null;
        }
        return ANSI_ESCAPE.matcher(text).replaceAll("");
    }
}
