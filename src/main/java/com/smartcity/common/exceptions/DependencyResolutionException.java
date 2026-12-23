package com.smartcity.common.exceptions;

/**
 * Raised when the dependency container cannot construct a requested type.
 */
public final class DependencyResolutionException extends SmartCityException {

    public DependencyResolutionException(String message) {
        super(message);
    }

    public DependencyResolutionException(String message, Throwable cause) {
        super(message, cause);
    }
}
