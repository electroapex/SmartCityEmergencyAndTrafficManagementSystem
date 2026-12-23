package com.smartcity.cli.commands.options;

import com.smartcity.cli.formatters.OutputFormat;
import picocli.CommandLine.Option;

/**
 * Standard structured-output selector.
 */
public final class FormatOption {

    @Option(
            names = {"-f", "--format"},
            paramLabel = "FORMAT",
            defaultValue = "table",
            description = "Output format: ${COMPLETION-CANDIDATES}.")
    private OutputFormat format;

    public OutputFormat format() {
        return format;
    }
}
