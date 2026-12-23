package com.smartcity.cli.commands.options;

import com.smartcity.cli.validation.NonNegativeIntegerConverter;
import com.smartcity.cli.validation.PositiveIntegerConverter;
import picocli.CommandLine.Option;

/**
 * Standard result-window options for list and history commands.
 */
public final class PagingOptions {

    @Option(
            names = {"-l", "--limit"},
            paramLabel = "N",
            defaultValue = "20",
            converter = PositiveIntegerConverter.class,
            description = "Maximum number of results to return (default: ${DEFAULT-VALUE}).")
    private int limit;

    @Option(
            names = "--offset",
            paramLabel = "N",
            defaultValue = "0",
            converter = NonNegativeIntegerConverter.class,
            description = "Number of results to skip (default: ${DEFAULT-VALUE}).")
    private int offset;

    public int limit() {
        return limit;
    }

    public int offset() {
        return offset;
    }
}
