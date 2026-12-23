package com.smartcity.common.exceptions;

/**
 * Raised when a requested operation violates a business invariant.
 */
public final class DomainRuleException extends SmartCityException {

    public DomainRuleException(String message) {
        super(message);
    }
}
