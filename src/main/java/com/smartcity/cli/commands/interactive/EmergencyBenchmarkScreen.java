package com.smartcity.cli.commands.interactive;

import com.smartcity.analytics.EmergencyBenchmark;
import com.smartcity.cli.formatters.TuiTheme;
import com.smartcity.cli.interactive.KeyStroke;
import com.smartcity.cli.interactive.TerminalKey;
import com.smartcity.common.utilities.TextWidth;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Objects;

/**
 * Runs and displays the real min-heap vs. array-queue benchmark.
 */
public final class EmergencyBenchmarkScreen implements TuiScreen {

    private final TuiTheme theme;
    private final EmergencyBenchmark benchmark = new EmergencyBenchmark();

    private List<EmergencyBenchmark.BenchmarkResult> results = List.of();
    private boolean hasRun;

    public EmergencyBenchmarkScreen(TuiTheme theme) {
        this.theme = Objects.requireNonNull(theme, "theme");
    }

    @Override
    public String title() {
        return "Emergency Benchmark Analysis";
    }

    @Override
    public List<String> body(int width, int height) {
        List<String> lines = new ArrayList<>();
        lines.add(theme.bold("BENCHMARK ANALYSIS"));
        lines.add("Custom min-heap vs. simple array-based priority queue.");
        lines.add("");

        if (!hasRun) {
            lines.add("Press Enter or 'r' to run the benchmark.");
            lines.add("Datasets: 100, 1,000 and 10,000 identical emergency calls.");
            lines.add("Each implementation receives the same call objects.");
            lines.add("");
            lines.addAll(complexityLines());
            return lines;
        }

        lines.addAll(renderTable(width));
        lines.add("");
        lines.addAll(complexityLines());
        return lines;
    }

    private List<String> renderTable(int width) {
        String[] headers = {
                "Size", "Heap ins", "Heap ext", "Heap total",
                "Array ins", "Array ext", "Array total", "Speedup"
        };
        List<String[]> rows = new ArrayList<>();
        for (EmergencyBenchmark.BenchmarkResult result : results) {
            double speedup = result.heapTotalNanos() == 0
                    ? 0
                    : (double) result.arrayTotalNanos() / result.heapTotalNanos();
            rows.add(new String[]{
                    Integer.toString(result.size()),
                    millis(result.heapInsertNanos()),
                    millis(result.heapExtractNanos()),
                    millis(result.heapTotalNanos()),
                    millis(result.arrayInsertNanos()),
                    millis(result.arrayExtractNanos()),
                    millis(result.arrayTotalNanos()),
                    String.format(Locale.ROOT, "%.1fx", speedup)
            });
        }

        int columns = headers.length;
        int[] widths = new int[columns];
        for (int index = 0; index < columns; index++) {
            widths[index] = headers[index].length();
        }
        for (String[] row : rows) {
            for (int index = 0; index < columns; index++) {
                widths[index] = Math.max(widths[index], row[index].length());
            }
        }
        int available = Math.max(columns * 3, width);
        while (sum(widths) + (columns - 1) * 2 > available) {
            int widest = 0;
            for (int index = 1; index < columns; index++) {
                if (widths[index] > widths[widest]) {
                    widest = index;
                }
            }
            if (widths[widest] <= 3) {
                break;
            }
            widths[widest]--;
        }

        List<String> lines = new ArrayList<>();
        lines.add(theme.bold(renderRow(headers, widths)));
        lines.add(theme.dim(renderSeparator(widths)));
        for (String[] row : rows) {
            lines.add(renderRow(row, widths));
        }
        lines.add(theme.dim("Times are milliseconds. Speedup = array total / heap total."));
        return lines;
    }

    private static String renderRow(String[] cells, int[] widths) {
        StringBuilder line = new StringBuilder();
        for (int index = 0; index < widths.length; index++) {
            if (index > 0) {
                line.append("  ");
            }
            line.append(TextWidth.padRight(
                    TextWidth.truncate(cells[index], widths[index]), widths[index]));
        }
        return line.toString();
    }

    private static String renderSeparator(int[] widths) {
        StringBuilder line = new StringBuilder();
        for (int index = 0; index < widths.length; index++) {
            if (index > 0) {
                line.append("  ");
            }
            line.append("-".repeat(widths[index]));
        }
        return line.toString();
    }

    private static int sum(int[] values) {
        int total = 0;
        for (int value : values) {
            total += value;
        }
        return total;
    }

    private static String millis(long nanos) {
        return String.format(Locale.ROOT, "%.2f", nanos / 1_000_000.0);
    }

    private static List<String> complexityLines() {
        return List.of(
                "Complexity",
                "  Insert       O(log n)",
                "  Extract-Min  O(log n)",
                "  Peek-Min     O(1)",
                "  Build Heap   O(n)",
                "  Search       O(n)",
                "The array baseline scans for the minimum on every extraction,",
                "so n extractions cost O(n²) in total.");
    }

    @Override
    public ScreenResult handle(KeyStroke key) {
        switch (key.key()) {
            case ENTER -> runBenchmark();
            case LEFT, ESCAPE -> {
                return ScreenResult.pop();
            }
            case PAGE_UP, PAGE_DOWN -> {
                // The benchmark screen is short; scrolling is handled by the frame.
            }
            case CHARACTER -> {
                char character = Character.toLowerCase(key.character());
                if (character == 'r') {
                    runBenchmark();
                } else if (character == 'q') {
                    return ScreenResult.pop();
                }
            }
            default -> {
                // Ignore other keys.
            }
        }
        return ScreenResult.none();
    }

    private void runBenchmark() {
        results = benchmark.run();
        hasRun = true;
    }

    @Override
    public String footerHints() {
        return "Enter/r run  ←/Esc back  q back";
    }

    @Override
    public String statusMessage() {
        return hasRun ? "Benchmark complete - press r to re-run." : "";
    }
}
