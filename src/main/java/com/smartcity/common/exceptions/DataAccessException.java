package com.smartcity.common.exceptions;

/**
 * Raised when persisted data cannot be read, validated or written safely.
 */
public class DataAccessException extends SmartCityException {

    public DataAccessException(String message) {
        super(message);
    }

    public DataAccessException(String message, Throwable cause) {
        super(message, cause);
    }
}
