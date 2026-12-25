package com.smartcity.cli.commands.interactive;

import com.smartcity.cli.formatters.TuiTheme;
import com.smartcity.cli.interactive.KeyStroke;
import com.smartcity.cli.interactive.TerminalKey;
import com.smartcity.common.utilities.TextWidth;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.function.Function;
import java.util.function.Supplier;

/**
 * Structured, boxed, paginated table with proportional column widths.
 */
public final class TableScreen<T> implements TuiScreen {

    public static final int PAGE_SIZE = 16;
    private static final int MIN_COLUMN_WIDTH = 4;
    private static final int CELL_PADDING = 2;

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
            return List.of(
                    "",
                    "  " + theme.warningBadge(" EMPTY ") + "  No records found for " + title + ".",
                    "",
                    "  Press ← or Esc to go back.");
        }
        int totalPages = totalPages(rows.size());
        page = Math.max(0, Math.min(page, totalPages - 1));
        selectedIndex = Math.max(0, Math.min(selectedIndex, rows.size() - 1));

        List<T> pageRows = pageRows(rows);
        int[] widths = columnWidths(pageRows, width);

        List<String> lines = new ArrayList<>();
        lines.add(paginationBar(rows.size(), totalPages, width));
        lines.add("");
        lines.add(theme.border(border('┌', '─', '┬', '┐', widths)));
        lines.add(renderRow(
                columns.stream().map(TableColumn::header).toList(), widths, false, true, theme));
        lines.add(theme.border(border('├', '─', '┼', '┤', widths)));
        for (int offset = 0; offset < pageRows.size(); offset++) {
            int index = page * PAGE_SIZE + offset;
            T row = pageRows.get(offset);
            lines.add(renderRow(
                    columns.stream()
                            .map(column -> column.value().apply(row))
                            .toList(),
                    widths,
                    index == selectedIndex,
                    false,
                    theme));
        }
        lines.add(theme.border(border('└', '─', '┴', '┘', widths)));
        lines.add("");
        lines.add(theme.dim("  " + (sum(widths) + columns.size() * CELL_PADDING + columns.size() + 1)
                + "-char table  │  PgUp/PgDn page  │  Enter inspect  │  ← back"));
        return lines;
    }

    private String paginationBar(int rowCount, int totalPages, int width) {
        int from = page * PAGE_SIZE + 1;
        int to = Math.min(rowCount, (page + 1) * PAGE_SIZE);
        String left = "  " + theme.accent("◆ " + title.toUpperCase()) + "  ";
        String counts = "Records " + from + "-" + to + " of " + rowCount
                + "  │  Page " + (page + 1) + "/" + totalPages
                + "  │  " + PAGE_SIZE + " per page";
        int padding = Math.max(0, width - TextWidth.visibleLength(left) - TextWidth.visibleLength(counts) - 2);
        return left + " ".repeat(padding) + theme.successBadge(" " + counts + " ");
    }

    private List<T> pageRows(List<T> rows) {
        int from = Math.min(page * PAGE_SIZE, rows.size());
        int to = Math.min(from + PAGE_SIZE, rows.size());
        return rows.subList(from, to);
    }

    private int totalPages(int rowCount) {
        return Math.max(1, (rowCount + PAGE_SIZE - 1) / PAGE_SIZE);
    }

    /**
     * Allocates column widths by largest-remainder proportional share of each
     * column's excess over the minimum width. Wide columns receive more room
     * while short columns stay legible even on tables with many columns.
     */
    private int[] columnWidths(List<T> pageRows, int width) {
        return columnWidths(columns, pageRows, width);
    }

    /** Renders a non-interactive boxed table, used inside composite screens. */
    public static <T> List<String> renderTable(
            List<TableColumn<T>> columns, List<T> rows, int width, TuiTheme theme) {
        Objects.requireNonNull(columns, "columns");
        Objects.requireNonNull(rows, "rows");
        Objects.requireNonNull(theme, "theme");
        if (columns.isEmpty() || rows.isEmpty()) {
            return List.of();
        }
        int[] widths = columnWidths(columns, rows, width);
        List<String> lines = new ArrayList<>();
        lines.add(theme.border(border('┌', '─', '┬', '┐', widths)));
        lines.add(renderRow(
                columns.stream().map(TableColumn::header).toList(), widths,
                false, true, theme));
        lines.add(theme.border(border('├', '─', '┼', '┤', widths)));
        for (T row : rows) {
            lines.add(renderRow(
                    columns.stream().map(column -> column.value().apply(row)).toList(),
                    widths, false, false, theme));
        }
        lines.add(theme.border(border('└', '─', '┴', '┘', widths)));
        return lines;
    }

    private static <T> int[] columnWidths(
            List<TableColumn<T>> columns, List<T> pageRows, int width) {
        int columnCount = columns.size();
        int[] natural = new int[columnCount];

        for (int index = 0; index < columnCount; index++) {
            natural[index] = TextWidth.visibleLength(columns.get(index).header());
            for (T row : pageRows) {
                natural[index] = Math.max(
                        natural[index],
                        TextWidth.visibleLength(columns.get(index).value().apply(row)));
            }
        }

        // Rendered width = 1 leading border + n*(width + 2 padding) + n trailing borders.
        int separators = columnCount * CELL_PADDING + columnCount + 1;
        int available = Math.max(columnCount * MIN_COLUMN_WIDTH, width - separators);
        int[] fitted = new int[columnCount];
        int[] base = new int[columnCount];
        int baseTotal = 0;
        for (int index = 0; index < columnCount; index++) {
            int header = TextWidth.visibleLength(columns.get(index).header());
            base[index] = Math.min(natural[index],
                    Math.max(MIN_COLUMN_WIDTH, header));
            baseTotal += base[index];
        }
        if (baseTotal > available) {
            // Too many wide headers: fall back to minimum widths and share the rest.
            int[] minimum = new int[columnCount];
            java.util.Arrays.fill(minimum, MIN_COLUMN_WIDTH);
            int extra = available - sum(minimum);
            for (int offset = 0; offset < extra; offset++) {
                minimum[offset % columnCount]++;
            }
            return minimum;
        }
        System.arraycopy(base, 0, fitted, 0, columnCount);
        int distributable = available - baseTotal;

        double[] excess = new double[columnCount];
        double totalExcess = 0;
        for (int index = 0; index < columnCount; index++) {
            excess[index] = Math.max(0, natural[index] + 1 - base[index]);
            totalExcess += excess[index];
        }
        if (totalExcess <= 0) {
            for (int offset = 0; offset < distributable; offset++) {
                fitted[offset % columnCount]++;
            }
            return fitted;
        }

        double[] exact = new double[columnCount];
        for (int index = 0; index < columnCount; index++) {
            exact[index] = distributable * excess[index] / totalExcess;
            fitted[index] += (int) Math.floor(exact[index]);
        }
        Integer[] order = new Integer[columnCount];
        for (int index = 0; index < columnCount; index++) {
            order[index] = index;
        }
        java.util.Arrays.sort(order, java.util.Comparator.comparingDouble(
                (Integer index) -> exact[index] - Math.floor(exact[index])).reversed());
        int leftover = Math.max(0, available - sum(fitted));
        for (int offset = 0; offset < leftover; offset++) {
            fitted[order[offset % columnCount]]++;
        }
        return fitted;
    }

    private static int sum(int[] values) {
        int total = 0;
        for (int value : values) {
            total += value;
        }
        return total;
    }

    private static String renderRow(
            List<String> cells, int[] widths, boolean selected, boolean header, TuiTheme theme) {
        StringBuilder line = new StringBuilder(theme.border("│"));
        for (int index = 0; index < widths.length; index++) {
            String cell = TextWidth.truncate(
                    cells.get(index) == null ? "" : cells.get(index), widths[index]);
            String padded = " " + TextWidth.padRight(cell, widths[index]) + " ";
            line.append(header ? theme.bold(padded) : padded);
            line.append(theme.border("│"));
        }
        String rendered = line.toString();
        if (header) {
            return theme.successBadge(rendered);
        }
        return selected ? theme.selected(rendered) : rendered;
    }

    private static String border(char left, char fill, char joint, char right, int[] widths) {
        StringBuilder line = new StringBuilder();
        line.append(left);
        for (int index = 0; index < widths.length; index++) {
            line.append(String.valueOf(fill).repeat(widths[index] + 2));
            line.append(index == widths.length - 1 ? right : joint);
        }
        return line.toString();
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
        return "↑/↓ row  ←/→ page  PgUp/PgDn page  Home/End first/last  Enter inspect  ←/Esc back";
    }
}
