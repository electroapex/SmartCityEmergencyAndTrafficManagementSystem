package com.smartcity.cli.formatters;

import com.smartcity.common.utilities.AnsiStyle;

import java.util.List;
import java.util.Objects;

/**
 * Renders bulleted or numbered lists, with a consistent empty-result message.
 */
public final class ListFormatter {

    private static final String NEW_LINE = System.lineSeparator();

    private final AnsiStyle style;

    public ListFormatter(AnsiStyle style) {
        this.style = Objects.requireNonNull(style, "style");
    }

    public String format(List<String> items, String emptySubject) {
        if (items == null || items.isEmpty()) {
            return EmptyResultFormatter.format(emptySubject);
        }
        StringBuilder rendered = new StringBuilder();
        for (String item : items) {
            rendered.append("  ").append(style.cyan("-")).append(' ')
                    .append(Objects.requireNonNull(item, "item")).append(NEW_LINE);
        }
        return rendered.toString();
    }

    public String formatNumbered(List<String> items, String emptySubject) {
        if (items == null || items.isEmpty()) {
            return EmptyResultFormatter.format(emptySubject);
        }
        StringBuilder rendered = new StringBuilder();
        for (int index = 0; index < items.size(); index++) {
            rendered.append("  ").append(style.cyan(Integer.toString(index + 1))).append(". ")
                    .append(Objects.requireNonNull(items.get(index), "item")).append(NEW_LINE);
        }
        return rendered.toString();
    }
}
