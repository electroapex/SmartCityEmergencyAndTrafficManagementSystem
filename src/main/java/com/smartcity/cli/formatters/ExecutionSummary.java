package com.smartcity.cli.formatters;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;

/**
 * Machine- and human-friendly summary of one command execution.
 */
public record ExecutionSummary(
        String command,
        String outcome,
        String duration,
        Map<String, String> details) {

    public ExecutionSummary {
        command = requireText(command, "command");
        outcome = requireText(outcome, "outcome");
        duration = requireText(duration, "duration");
        Objects.requireNonNull(details, "details");
        details = Collections.unmodifiableMap(new LinkedHashMap<>(details));
    }

    private static String requireText(String value, String name) {
        Objects.requireNonNull(value, name);
        String stripped = value.strip();
        if (stripped.isEmpty()) {
            throw new IllegalArgumentException(name + " must not be blank");
        }
        return stripped;
    }
}
