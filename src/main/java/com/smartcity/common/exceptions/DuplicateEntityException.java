package com.smartcity.common.exceptions;

/**
 * Raised when a record with the same identifier already exists.
 */
public final class DuplicateEntityException extends DataAccessException {

    public DuplicateEntityException(String message) {
        super(message);
    }
}
