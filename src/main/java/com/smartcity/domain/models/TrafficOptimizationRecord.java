package com.smartcity.domain.models;

import com.smartcity.common.utilities.DomainValidation;

import java.time.Instant;
import java.util.Objects;

/**
 * Persisted summary of a traffic signal optimization run.
 */
public record TrafficOptimizationRecord(
        String runId,
        String method,
        int cycleSeconds,
        int budgetUsedSeconds,
        int signalCount,
        int totalVehicles,
        double baselineWaitingTimeSeconds,
        double totalWaitingTimeSeconds,
        double waitingTimeReductionSeconds,
        long executionTimeNanos,
        boolean constraintsSatisfied,
        int timeStepSeconds,
        Instant computedAt) {

    public TrafficOptimizationRecord {
        runId = DomainValidation.requireIdentifier(runId, "runId");
        method = DomainValidation.requireText(method, "method");
        cycleSeconds = DomainValidation.requirePositive(cycleSeconds, "cycleSeconds");
        budgetUsedSeconds = DomainValidation.requireNonNegative(budgetUsedSeconds, "budgetUsedSeconds");
        signalCount = DomainValidation.requireNonNegative(signalCount, "signalCount");
        totalVehicles = DomainValidation.requireNonNegative(totalVehicles, "totalVehicles");
        baselineWaitingTimeSeconds = DomainValidation.requireNonNegativeFinite(
                baselineWaitingTimeSeconds, "baselineWaitingTimeSeconds");
        totalWaitingTimeSeconds = DomainValidation.requireNonNegativeFinite(
                totalWaitingTimeSeconds, "totalWaitingTimeSeconds");
        waitingTimeReductionSeconds = DomainValidation.requireNonNegativeFinite(
                waitingTimeReductionSeconds, "waitingTimeReductionSeconds");
        computedAt = Objects.requireNonNull(computedAt, "computedAt");
    }
}
