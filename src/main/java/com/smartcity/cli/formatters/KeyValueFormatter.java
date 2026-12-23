package com.smartcity.cli.formatters;

import com.smartcity.common.utilities.AnsiStyle;
import com.smartcity.common.utilities.TextWidth;

import java.util.Map;
import java.util.Objects;

/**
 * Aligns two-column information such as status dashboards and summaries.
 */
public final class KeyValueFormatter {

    private static final String NEW_LINE = System.lineSeparator();

    private final AnsiStyle style;

    public KeyValueFormatter(AnsiStyle style) {
        this.style = Objects.requireNonNull(style, "style");
    }

    public String format(Map<String, String> values) {
        if (values == null || values.isEmpty()) {
            return "";
        }
        int keyWidth = values.keySet().stream()
                .mapToInt(TextWidth::visibleLength)
                .max()
                .orElse(0);
        StringBuilder rendered = new StringBuilder();
        values.forEach((key, value) -> {
            String label = key + ":";
            int padding = Math.max(1, keyWidth + 2 - TextWidth.visibleLength(label));
            rendered.append(style.bold(label))
                    .append(" ".repeat(padding))
                    .append(value == null ? "" : value)
                    .append(NEW_LINE);
        });
        return rendered.toString();
    }
}
