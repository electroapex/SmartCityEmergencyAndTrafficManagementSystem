package com.smartcity.domain.models;

import com.smartcity.common.utilities.DomainValidation;

/**
 * Green-light timing for one traffic signal.
 *
 * <p>The current green duration must stay within the configured minimum and
 * maximum bounds.</p>
 */
public record TrafficTiming(
        int minimumGreenSeconds,
        int maximumGreenSeconds,
        int currentGreenSeconds) {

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
    }

    public int greenRangeSeconds() {
        return maximumGreenSeconds - minimumGreenSeconds;
    }

    public TrafficTiming withCurrentGreenSeconds(int seconds) {
        return new TrafficTiming(minimumGreenSeconds, maximumGreenSeconds, seconds);
    }
}
