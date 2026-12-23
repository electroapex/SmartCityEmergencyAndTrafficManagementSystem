package com.smartcity.domain.enums;

/**
 * Lifecycle state of an emergency call.
 */
public enum EmergencyStatus {
    PENDING,
    DISPATCHED,
    COMPLETED,
    CANCELLED;

    public boolean isTerminal() {
        return this == COMPLETED || this == CANCELLED;
    }

    public boolean isActive() {
        return !isTerminal();
    }
}
