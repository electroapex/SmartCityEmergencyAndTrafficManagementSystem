package com.smartcity.common.exceptions;

/**
 * Raised when an interactive terminal prompt cannot be started or completed.
 */
public final class InteractiveException extends SmartCityException {

    public InteractiveException(String message) {
        super(message);
    }

    public InteractiveException(String message, Throwable cause) {
        super(message, cause);
    }
}
