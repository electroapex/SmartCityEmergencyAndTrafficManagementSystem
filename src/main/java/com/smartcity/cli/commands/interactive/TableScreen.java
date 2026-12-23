package com.smartcity.cli.commands.interactive;

import com.smartcity.cli.interactive.KeyStroke;
import com.smartcity.cli.interactive.TerminalKey;
import com.smartcity.cli.formatters.TuiTheme;
import com.smartcity.common.utilities.TextWidth;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.function.Function;
import java.util.function.Supplier;

/**
 * Paginated, keyboard-driven table of records.
 */
public final class TableScreen<T> implements TuiScreen {

    public static final int PAGE_SIZE = 8;

    private final String title;
    private final Supplier<List<T>> rowsSupplier;
    private final List<TableColumn<T>> columns;
    private final Function<T, ScreenResult> onSelect;
    private final Supplier<ScreenResult> backAction;
    private final TuiTheme theme;

    private int selectedIndex;
    private int page;

    public TableScreen(
            String title,
            Supplier<List<T>> rowsSupplier,
            List<TableColumn<T>> columns,
            Function<T, ScreenResult> onSelect,
            Supplier<ScreenResult> backAction,
            TuiTheme theme) {
        this.title = Objects.requireNonNull(title, "title");
        this.rowsSupplier = Objects.requireNonNull(rowsSupplier, "rowsSupplier");
        this.columns = List.copyOf(Objects.requireNonNull(columns, "columns"));
        this.onSelect = Objects.requireNonNull(onSelect, "onSelect");
        this.backAction = Objects.requireNonNull(backAction, "backAction");
        this.theme = Objects.requireNonNull(theme, "theme");
        if (this.columns.isEmpty()) {
            throw new IllegalArgumentException("columns must not be empty");
        }
    }

    @Override
    public String title() {
        return title;
    }

    @Override
    public List<String> body(int width, int height) {
        List<T> rows = rowsSupplier.get();
        if (rows.isEmpty()) {
            return List.of("", "  No records found.", "", "  Press ← to go back.");
        }
        int totalPages = totalPages(rows.size());
        page = Math.max(0, Math.min(page, totalPages - 1));
        selectedIndex = Math.max(0, Math.min(selectedIndex, rows.size() - 1));

        List<T> pageRows = pageRows(rows);
        int[] widths = columnWidths(rows, width);

        List<String> lines = new ArrayList<>();
        lines.add("  " + rows.size() + " record(s)  │  Page "
                + theme.accent((page + 1) + "/" + totalPages)
                + "  │  " + PAGE_SIZE + " per page");
        lines.add("");
        lines.add(renderRow(
                columns.stream().map(TableColumn::header).toList(), widths, false, true));
        lines.add(renderSeparator(widths));
        for (int offset = 0; offset < pageRows.size(); offset++) {
            int index = page * PAGE_SIZE + offset;
            T row = pageRows.get(offset);
            lines.add(renderRow(
                    columns.stream().map(column -> column.value().apply(row)).toList(),
                    widths,
                    index == selectedIndex,
                    false));
        }
        return lines;
    }

    private List<T> pageRows(List<T> rows) {
        int from = Math.min(page * PAGE_SIZE, rows.size());
        int to = Math.min(from + PAGE_SIZE, rows.size());
        return rows.subList(from, to);
    }

    private int totalPages(int rowCount) {
        return Math.max(1, (rowCount + PAGE_SIZE - 1) / PAGE_SIZE);
    }

    private int[] columnWidths(List<T> rows, int width) {
        int columnCount = columns.size();
        int[] widths = new int[columnCount];
        for (int index = 0; index < columnCount; index++) {
            widths[index] = TextWidth.visibleLength(columns.get(index).header());
        }
        for (T row : pageRows(rows)) {
            for (int index = 0; index < columnCount; index++) {
                widths[index] = Math.max(
                        widths[index],
                        TextWidth.visibleLength(columns.get(index).value().apply(row)));
            }
        }
        int available = Math.max(columnCount * 4, width - 2 - (columnCount - 1) * 2);
        while (sum(widths) > available) {
            int widest = 0;
            for (int index = 1; index < columnCount; index++) {
                if (widths[index] > widths[widest]) {
                    widest = index;
                }
            }
            if (widths[widest] <= 4) {
                break;
            }
            widths[widest]--;
        }
        return widths;
    }

    private static int sum(int[] values) {
        int total = 0;
        for (int value : values) {
            total += value;
        }
        return total;
    }

    private String renderRow(List<String> cells, int[] widths, boolean selected, boolean header) {
        StringBuilder line = new StringBuilder("  ");
        for (int index = 0; index < widths.length; index++) {
            if (index > 0) {
                line.append("  ");
            }
            String cell = TextWidth.truncate(cells.get(index), widths[index]);
            line.append(TextWidth.padRight(cell, widths[index]));
        }
        String rendered = line.toString();
        if (header) {
            return theme.successBadge(rendered);
        }
        if (selected) {
            int tableWidth = 2 + sum(widths) + 2 * (widths.length - 1);
            return theme.selected(TextWidth.padRight(rendered, tableWidth));
        }
        return rendered;
    }

    private String renderSeparator(int[] widths) {
        StringBuilder line = new StringBuilder("  ");
        for (int index = 0; index < widths.length; index++) {
            if (index > 0) {
                line.append("  ");
            }
            line.append("-".repeat(widths[index]));
        }
        return theme.dim(line.toString());
    }

    @Override
    public ScreenResult handle(KeyStroke key) {
        List<T> rows = rowsSupplier.get();
        if (rows.isEmpty()) {
            return switch (key.key()) {
                case LEFT, ESCAPE -> backAction.get();
                case CHARACTER -> Character.toLowerCase(key.character()) == 'q'
                        ? backAction.get()
                        : ScreenResult.none();
                default -> ScreenResult.none();
            };
        }

        int totalPages = totalPages(rows.size());
        switch (key.key()) {
            case UP -> {
                selectedIndex = Math.max(0, selectedIndex - 1);
                page = selectedIndex / PAGE_SIZE;
            }
            case DOWN -> {
                selectedIndex = Math.min(rows.size() - 1, selectedIndex + 1);
                page = selectedIndex / PAGE_SIZE;
            }
            case PAGE_UP -> {
                page = Math.max(0, page - 1);
                selectedIndex = page * PAGE_SIZE;
            }
            case PAGE_DOWN -> {
                page = Math.min(totalPages - 1, page + 1);
                selectedIndex = Math.min(rows.size() - 1, page * PAGE_SIZE);
            }
            case HOME -> {
                page = 0;
                selectedIndex = 0;
            }
            case END -> {
                page = totalPages - 1;
                selectedIndex = rows.size() - 1;
            }
            case ENTER, RIGHT -> {
                return onSelect.apply(rows.get(selectedIndex));
            }
            case LEFT, ESCAPE -> {
                return backAction.get();
            }
            case CHARACTER -> {
                char character = Character.toLowerCase(key.character());
                if (character == 'q') {
                    return backAction.get();
                }
                if (character == 'j') {
                    selectedIndex = Math.min(rows.size() - 1, selectedIndex + 1);
                    page = selectedIndex / PAGE_SIZE;
                } else if (character == 'k') {
                    selectedIndex = Math.max(0, selectedIndex - 1);
                    page = selectedIndex / PAGE_SIZE;
                }
            }
            default -> {
                // Ignore other keys.
            }
        }
        return ScreenResult.none();
    }

    @Override
    public String footerHints() {
        return "↑/↓ row  PgUp/PgDn page  Home/End first/last  →/Enter open  ←/Esc back";
    }
}
