package com.smartcity.common.exceptions;

/**
 * Raised when an update targets a record that does not exist.
 */
public final class EntityNotFoundException extends DataAccessException {

    public EntityNotFoundException(String message) {
        super(message);
    }
}
