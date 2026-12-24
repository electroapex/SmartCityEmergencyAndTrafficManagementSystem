package com.smartcity.domain.enums;

/**
 * Lifecycle state of an ambulance journey.
 */
public enum JourneyStatus {
    PLANNED,
    IN_PROGRESS,
    REROUTING,
    COMPLETED,
    CANCELLED;

    /** Active journeys are still tracked and eligible for automatic rerouting. */
    public boolean isActive() {
        return this == PLANNED || this == IN_PROGRESS || this == REROUTING;
    }

    public boolean isTerminal() {
        return this == COMPLETED || this == CANCELLED;
    }
}
