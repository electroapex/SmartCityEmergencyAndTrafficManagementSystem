package com.smartcity.domain.models;

import com.smartcity.common.utilities.DomainValidation;

import java.time.Instant;
import java.util.Objects;

/**
 * Outcome of optimizing one traffic signal.
 */
public record TrafficOptimizationResult(
        String signalId,
        TrafficTiming previousTiming,
        TrafficTiming optimizedTiming,
        int vehiclesCleared,
        double waitingTimeReductionSeconds,
        Instant computedAt) {

    public TrafficOptimizationResult {
        signalId = DomainValidation.requireIdentifier(signalId, "signalId");
        previousTiming = Objects.requireNonNull(previousTiming, "previousTiming");
        optimizedTiming = Objects.requireNonNull(optimizedTiming, "optimizedTiming");
        vehiclesCleared = DomainValidation.requireNonNegative(vehiclesCleared, "vehiclesCleared");
        waitingTimeReductionSeconds = DomainValidation.requireNonNegativeFinite(
                waitingTimeReductionSeconds, "waitingTimeReductionSeconds");
        computedAt = DomainValidation.requireTimestamp(computedAt, "computedAt");
    }

    public int greenTimeDeltaSeconds() {
        return optimizedTiming.currentGreenSeconds() - previousTiming.currentGreenSeconds();
    }

    public boolean isImprovement() {
        return waitingTimeReductionSeconds > 0 || greenTimeDeltaSeconds() > 0;
    }
}
