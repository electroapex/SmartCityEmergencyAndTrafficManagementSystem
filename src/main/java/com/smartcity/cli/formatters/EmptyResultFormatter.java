package com.smartcity.cli.formatters;

/**
 * Consistent rendering for empty result sets.
 */
public final class EmptyResultFormatter {

    private EmptyResultFormatter() {
    }

    public static String format(String subject) {
        String label = subject == null || subject.isBlank() ? "results" : subject.trim();
        return "No " + label + " found." + System.lineSeparator();
    }
}
