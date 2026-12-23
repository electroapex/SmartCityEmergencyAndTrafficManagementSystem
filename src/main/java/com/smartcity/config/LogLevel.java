package com.smartcity.config;

import java.util.Locale;

/**
 * Log levels accepted by the application configuration.
 */
public enum LogLevel {
    TRACE,
    DEBUG,
    INFO,
    WARN,
    ERROR,
    OFF;

    public static LogLevel parse(String value) {
        if (value == null || value.isBlank()) {
            return INFO;
        }
        try {
            return valueOf(value.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException exception) {
            throw new IllegalArgumentException(
                    "Unsupported log level '" + value + "'. Expected one of: trace, debug, info, warn, error, off.",
                    exception);
        }
    }
}
