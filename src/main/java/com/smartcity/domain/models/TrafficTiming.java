package com.smartcity.domain.models;

import com.smartcity.common.utilities.DomainValidation;

/**
 * Green-light timing for one traffic signal within a shared intersection cycle.
 *
 * <p>The current green duration must stay within the configured minimum and
 * maximum bounds, and the bounds must fit inside the cycle duration.</p>
 */
public record TrafficTiming(
        int minimumGreenSeconds,
        int maximumGreenSeconds,
        int currentGreenSeconds,
        int cycleSeconds) {

    public TrafficTiming {
        minimumGreenSeconds = DomainValidation.requirePositive(minimumGreenSeconds, "minimumGreenSeconds");
        maximumGreenSeconds = DomainValidation.requirePositive(maximumGreenSeconds, "maximumGreenSeconds");
        if (maximumGreenSeconds < minimumGreenSeconds) {
            throw new IllegalArgumentException(
                    "maximumGreenSeconds must be at least minimumGreenSeconds ("
                            + maximumGreenSeconds + " < " + minimumGreenSeconds + ")");
        }
        currentGreenSeconds = DomainValidation.requireRange(
                currentGreenSeconds, minimumGreenSeconds, maximumGreenSeconds, "currentGreenSeconds");
        cycleSeconds = DomainValidation.requirePositive(cycleSeconds, "cycleSeconds");
        if (cycleSeconds < minimumGreenSeconds) {
            throw new IllegalArgumentException(
                    "cycleSeconds must be at least minimumGreenSeconds ("
                            + cycleSeconds + " < " + minimumGreenSeconds + ")");
        }
    }

    /** Convenience constructor for signals without an explicit cycle duration. */
    public TrafficTiming(
            int minimumGreenSeconds, int maximumGreenSeconds, int currentGreenSeconds) {
        this(minimumGreenSeconds, maximumGreenSeconds, currentGreenSeconds,
                Math.max(120, maximumGreenSeconds));
    }

    public int greenRangeSeconds() {
        return maximumGreenSeconds - minimumGreenSeconds;
    }

    public TrafficTiming withCurrentGreenSeconds(int seconds) {
        return new TrafficTiming(minimumGreenSeconds, maximumGreenSeconds, seconds, cycleSeconds);
    }

    public TrafficTiming withBounds(int minimum, int maximum, int cycle) {
        return new TrafficTiming(minimum, maximum, currentGreenSeconds, cycle);
    }
}
