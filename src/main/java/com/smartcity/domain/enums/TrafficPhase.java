package com.smartcity.domain.enums;

/**
 * Phase displayed by a traffic signal, in the order used to schedule movements
 * within one optimization cycle.
 */
public enum TrafficPhase {
    RED,
    YELLOW,
    GREEN,
    ALL_RED;

    public boolean permitsTraffic() {
        return this == GREEN;
    }

    /**
     * Canonical service order for movements at one intersection:
     * green first, then yellow clearance, all-red clearance and red movements.
     * Optimization allocates green time in ascending order of this value, then
     * by signal ID, so the resulting schedule respects a fixed phase sequence.
     */
    public int sequenceOrder() {
        return switch (this) {
            case GREEN -> 0;
            case YELLOW -> 1;
            case ALL_RED -> 2;
            case RED -> 3;
        };
    }
}
