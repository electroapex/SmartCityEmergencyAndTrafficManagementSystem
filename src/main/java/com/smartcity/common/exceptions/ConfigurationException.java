package com.smartcity.common.exceptions;

/**
 * Raised when application configuration cannot be read or is invalid.
 */
public final class ConfigurationException extends SmartCityException {

    public ConfigurationException(String message) {
        super(message);
    }

    public ConfigurationException(String message, Throwable cause) {
        super(message, cause);
    }
}
