package com.smartcity.cli.formatters;

import com.smartcity.common.utilities.AnsiStyle;
import com.smartcity.common.utilities.TextWidth;

import java.util.List;
import java.util.Objects;

/**
 * Renders a {@link Table} as aligned plain text, ignoring ANSI sequences when
 * calculating column widths.
 */
public final class TableFormatter {

    private static final String COLUMN_SEPARATOR = "  ";

    private final AnsiStyle style;

    public TableFormatter(AnsiStyle style) {
        this.style = Objects.requireNonNull(style, "style");
    }

    public String format(Table table) {
        Objects.requireNonNull(table, "table");
        int columns = table.headers().size();
        int[] widths = new int[columns];

        for (int column = 0; column < columns; column++) {
            widths[column] = TextWidth.visibleLength(table.headers().get(column));
        }
        for (List<String> row : table.rows()) {
            for (int column = 0; column < columns; column++) {
                widths[column] = Math.max(widths[column], TextWidth.visibleLength(row.get(column)));
            }
        }

        StringBuilder rendered = new StringBuilder();
        appendRow(rendered, table.headers(), widths, true);
        appendSeparator(rendered, widths);
        for (List<String> row : table.rows()) {
            appendRow(rendered, row, widths, false);
        }
        return rendered.toString();
    }

    private void appendRow(StringBuilder target, List<String> cells, int[] widths, boolean header) {
        for (int column = 0; column < widths.length; column++) {
            if (column > 0) {
                target.append(COLUMN_SEPARATOR);
            }
            String cell = cells.get(column);
            boolean lastColumn = column == widths.length - 1;
            String padded = lastColumn ? cell : TextWidth.padRight(cell, widths[column]);
            target.append(header ? style.bold(padded) : padded);
        }
        target.append(System.lineSeparator());
    }

    private void appendSeparator(StringBuilder target, int[] widths) {
        for (int column = 0; column < widths.length; column++) {
            if (column > 0) {
                target.append(COLUMN_SEPARATOR);
            }
            target.append(style.dim("-".repeat(Math.max(1, widths[column]))));
        }
        target.append(System.lineSeparator());
    }
}
