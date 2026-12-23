package com.smartcity.common.exceptions;

/**
 * Raised when a command exists in the CLI architecture but its business
 * operation has not been implemented yet.
 */
public final class FeatureNotAvailableException extends SmartCityException {

    public FeatureNotAvailableException(String message) {
        super(message);
    }
}
