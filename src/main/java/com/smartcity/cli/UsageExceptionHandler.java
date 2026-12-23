package com.smartcity.cli;

import com.smartcity.cli.formatters.Output;
import picocli.CommandLine;
import picocli.CommandLine.IParameterExceptionHandler;
import picocli.CommandLine.ParameterException;

import java.util.Objects;

/**
 * Renders command-line usage errors consistently: the error message followed
 * by the usage of the command that failed.
 */
public final class UsageExceptionHandler implements IParameterExceptionHandler {

    private final Output output;

    public UsageExceptionHandler(Output output) {
        this.output = Objects.requireNonNull(output, "output");
    }

    @Override
    public int handleParseException(ParameterException exception, String[] args) {
        CommandLine commandLine = exception.getCommandLine();
        output.error(exception.getMessage());
        if (commandLine != null) {
            output.blankLine();
            commandLine.usage(output.err());
        }
        output.err().flush();
        return ExitCodes.USAGE;
    }
}
