package com.smartcity.common.exceptions;

/**
 * Base type for expected application failures. Subclasses are mapped to
 * command exit codes by the CLI error handler.
 */
public class SmartCityException extends RuntimeException {

    public SmartCityException(String message) {
        super(message);
    }

    public SmartCityException(String message, Throwable cause) {
        super(message, cause);
    }
}
