package com.smartcity.cli.formatters;

import com.smartcity.common.utilities.AnsiStyle;
import com.smartcity.common.utilities.TextWidth;

import java.util.Locale;
import java.util.Objects;

/**
 * Renders verbose execution summaries.
 */
public final class ExecutionSummaryFormatter {

    private static final String NEW_LINE = System.lineSeparator();
    private static final int LABEL_WIDTH = 8;

    private final AnsiStyle style;

    public ExecutionSummaryFormatter(AnsiStyle style) {
        this.style = Objects.requireNonNull(style, "style");
    }

    public String format(ExecutionSummary summary) {
        Objects.requireNonNull(summary, "summary");
        int labelWidth = Math.max(LABEL_WIDTH, summary.details().keySet().stream()
                .mapToInt(TextWidth::visibleLength)
                .max()
                .orElse(0));

        StringBuilder rendered = new StringBuilder();
        rendered.append(style.bold("Execution summary")).append(NEW_LINE);
        appendField(rendered, "Command", summary.command(), labelWidth);
        appendField(rendered, "Outcome", renderOutcome(summary.outcome()), labelWidth);
        appendField(rendered, "Duration", summary.duration(), labelWidth);
        summary.details().forEach((key, value) ->
                appendField(rendered, key, value, labelWidth));
        return rendered.toString();
    }

    private static void appendField(StringBuilder rendered, String label, String value, int labelWidth) {
        rendered.append("  ")
                .append(TextWidth.padRight(label, labelWidth))
                .append("  ")
                .append(value)
                .append(NEW_LINE);
    }

    private String renderOutcome(String outcome) {
        return switch (outcome.toUpperCase(Locale.ROOT)) {
            case "SUCCESS" -> style.green(outcome);
            case "FAILURE" -> style.red(outcome);
            default -> outcome;
        };
    }
}
