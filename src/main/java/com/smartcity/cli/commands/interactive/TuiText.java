package com.smartcity.cli.commands.interactive;

import java.util.ArrayList;
import java.util.List;

/**
 * Plain-text layout helpers for TUI content.
 */
public final class TuiText {

    private TuiText() {
    }

    public static List<String> wrapAll(List<String> lines, int width) {
        List<String> result = new ArrayList<>();
        for (String line : lines) {
            result.addAll(wrap(line, width));
        }
        return result;
    }

    public static List<String> wrap(String line, int width) {
        if (width <= 0) {
            return List.of("");
        }
        String normalized = line == null ? "" : line.replace("\t", "    ");
        if (normalized.length() <= width) {
            return List.of(normalized);
        }

        int indentLength = 0;
        while (indentLength < normalized.length() && normalized.charAt(indentLength) == ' ') {
            indentLength++;
        }
        String indent = normalized.substring(0, indentLength);
        String body = normalized.substring(indentLength);
        List<String> result = new ArrayList<>();
        String prefix = indent;

        while (prefix.length() + body.length() > width) {
            int available = Math.max(1, width - prefix.length());
            int breakAt = body.lastIndexOf(' ', available);
            if (breakAt <= 0) {
                breakAt = available;
            }
            result.add((prefix + body.substring(0, breakAt)).stripTrailing());
            body = body.substring(breakAt).stripLeading();
            prefix = indent + "  ";
            if (prefix.length() >= width) {
                prefix = "";
            }
        }
        result.add(prefix + body);
        return result;
    }
}
