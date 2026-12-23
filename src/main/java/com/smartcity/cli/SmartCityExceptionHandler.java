package com.smartcity.cli;

import com.smartcity.cli.formatters.Output;
import com.smartcity.common.exceptions.ConfigurationException;
import com.smartcity.common.exceptions.FeatureNotAvailableException;
import com.smartcity.common.exceptions.SmartCityException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import picocli.CommandLine;
import picocli.CommandLine.IExecutionExceptionHandler;
import picocli.CommandLine.ParseResult;

import java.util.Objects;

/**
 * Maps expected application exceptions to user-facing messages and stable
 * exit codes.
 */
public final class SmartCityExceptionHandler implements IExecutionExceptionHandler {

    private static final Logger LOG = LoggerFactory.getLogger(SmartCityExceptionHandler.class);

    private final Output output;

    public SmartCityExceptionHandler(Output output) {
        this.output = Objects.requireNonNull(output, "output");
    }

    @Override
    public int handleExecutionException(
            Exception exception, CommandLine commandLine, ParseResult parseResult) {

        if (exception instanceof FeatureNotAvailableException) {
            output.warning(describe(exception));
            return ExitCodes.NOT_IMPLEMENTED;
        }
        if (exception instanceof ConfigurationException) {
            output.error(describe(exception));
            printDiagnostics(exception);
            LOG.warn("Configuration failure: {}", describe(exception));
            LOG.debug("Configuration failure details", exception);
            return ExitCodes.CONFIGURATION;
        }
        if (exception instanceof SmartCityException) {
            output.error(describe(exception));
            printDiagnostics(exception);
            LOG.warn("Command failed: {}: {}", commandName(parseResult), describe(exception));
            LOG.debug("Command failure details", exception);
            return ExitCodes.ERROR;
        }

        output.error("unexpected failure: " + describe(exception));
        printDiagnostics(exception);
        LOG.error("Unhandled exception while running command {}", commandName(parseResult), exception);
        return ExitCodes.ERROR;
    }

    private void printDiagnostics(Exception exception) {
        if (!output.verbose()) {
            return;
        }
        output.error("exception: " + exception.getClass().getName());
        Throwable cause = exception.getCause();
        int depth = 0;
        while (cause != null && depth < 5) {
            String message = cause.getMessage() == null ? "" : ": " + cause.getMessage();
            output.error("caused by: " + cause.getClass().getName() + message);
            cause = cause.getCause();
            depth++;
        }
    }

    private static String commandName(ParseResult parseResult) {
        return parseResult == null ? "unknown" : parseResult.commandSpec().qualifiedName();
    }

    private static String describe(Exception exception) {
        String message = exception.getMessage();
        return message == null || message.isBlank() ? exception.getClass().getSimpleName() : message;
    }
}
