package com.smartcity.algorithms;

import com.smartcity.domain.models.EmergencyCall;

import java.util.Comparator;

/**
 * Canonical emergency ordering: priority first (lower level is more urgent),
 * then arrival sequence for FIFO behavior among equal priorities.
 */
public final class EmergencyOrdering implements Comparator<EmergencyCall> {

    public static final EmergencyOrdering INSTANCE = new EmergencyOrdering();

    private EmergencyOrdering() {
    }

    @Override
    public int compare(EmergencyCall first, EmergencyCall second) {
        int priority = Integer.compare(first.priority().level(), second.priority().level());
        if (priority != 0) {
            return priority;
        }
        return Long.compare(first.arrivalSequence(), second.arrivalSequence());
    }
}
