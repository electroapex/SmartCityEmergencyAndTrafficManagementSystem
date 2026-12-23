package com.smartcity.cli.formatters;

import com.smartcity.common.utilities.AnsiStyle;
import com.smartcity.config.ApplicationConfig;

import java.io.PrintWriter;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Console abstraction used by commands. It centralizes message styling so
 * commands never write raw ANSI sequences or touch {@code System.out}
 * directly.
 */
public final class Output {

    private final PrintWriter out;
    private final PrintWriter err;
    private AnsiStyle style;
    private TableFormatter tableFormatter;
    private boolean verbose;

    public Output(PrintWriter out, PrintWriter err, boolean colorEnabled) {
        this.out = Objects.requireNonNull(out, "out");
        this.err = Objects.requireNonNull(err, "err");
        this.style = new AnsiStyle(colorEnabled);
        this.tableFormatter = new TableFormatter(style);
    }

    public static Output system(ApplicationConfig config) {
        Objects.requireNonNull(config, "config");
        return new Output(
                new PrintWriter(System.out, true),
                new PrintWriter(System.err, true),
                ColorSupport.isColorEnabled(config.colorMode()));
    }

    /**
     * Applies a runtime color override (for example the root {@code --no-color}
     * option). Formatting helpers always use the current style.
     */
    public void setColorEnabled(boolean colorEnabled) {
        this.style = new AnsiStyle(colorEnabled);
        this.tableFormatter = new TableFormatter(style);
    }

    public boolean verbose() {
        return verbose;
    }

    public void setVerbose(boolean verbose) {
        this.verbose = verbose;
    }

    public void verbose(String text) {
        if (verbose) {
            err.println(style.dim("debug: ") + text);
            err.flush();
        }
    }

    public void println(String text) {
        out.println(text);
        out.flush();
    }

    public void print(String text) {
        out.print(text);
        out.flush();
    }

    public void blankLine() {
        out.println();
        out.flush();
    }

    public void heading(String text) {
        out.println(style.bold(text));
        out.flush();
    }

    public void success(String text) {
        out.println(style.green(text));
        out.flush();
    }

    public void info(String text) {
        out.println(style.cyan("info: ") + text);
        out.flush();
    }

    public void warning(String text) {
        err.println(style.yellow("warning: ") + text);
        err.flush();
    }

    public void error(String text) {
        err.println(style.red("error: ") + text);
        err.flush();
    }

    public void table(Table table) {
        out.print(tableFormatter.format(table));
        out.flush();
    }

    public void list(List<String> items, String emptySubject) {
        out.print(new ListFormatter(style).format(items, emptySubject));
        out.flush();
    }

    public void keyValues(Map<String, String> values) {
        out.print(new KeyValueFormatter(style).format(values));
        out.flush();
    }

    public void empty(String subject) {
        out.print(EmptyResultFormatter.format(subject));
        out.flush();
    }

    public void summary(ExecutionSummary summary) {
        err.println();
        err.print(new ExecutionSummaryFormatter(style).format(summary));
        err.flush();
    }

    public PrintWriter out() {
        return out;
    }

    public PrintWriter err() {
        return err;
    }

    public AnsiStyle style() {
        return style;
    }

    public boolean colorEnabled() {
        return style.enabled();
    }
}
