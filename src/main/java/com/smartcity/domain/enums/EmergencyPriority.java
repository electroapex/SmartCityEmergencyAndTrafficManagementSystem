package com.smartcity.domain.enums;

import java.util.Comparator;

/**
 * Emergency urgency with a numeric level suitable for a min-heap.
 *
 * <p>Lower levels are more urgent. Use {@link #BY_URGENCY} when ordering is
 * needed: a min-heap over this comparator dequeues {@code CRITICAL} first.</p>
 */
public enum EmergencyPriority {
    CRITICAL(1),
    SERIOUS(2),
    NORMAL(3);

    public static final Comparator<EmergencyPriority> BY_URGENCY =
            Comparator.comparingInt(EmergencyPriority::level);

    private final int level;

    EmergencyPriority(int level) {
        this.level = level;
    }

    public int level() {
        return level;
    }

    public boolean isMoreUrgentThan(EmergencyPriority other) {
        return level < other.level;
    }

    @Override
    public String toString() {
        return name() + " (" + level + ")";
    }

    public static EmergencyPriority fromLevel(int level) {
        for (EmergencyPriority priority : values()) {
            if (priority.level == level) {
                return priority;
            }
        }
        throw new IllegalArgumentException("Unknown emergency priority level: " + level);
    }
}
