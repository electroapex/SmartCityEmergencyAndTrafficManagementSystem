package com.smartcity.algorithms;

import java.util.List;
import java.util.Objects;

/**
 * Complete result of a traffic signal optimization run (Greedy or DP).
 */
public record TrafficOptimizationPlan(
        String method,
        List<SignalAllocation> allocations,
        double totalWaitingTimeSeconds,
        double baselineWaitingTimeSeconds,
        int cycleSeconds,
        int budgetUsedSeconds,
        long executionTimeNanos,
        boolean constraintsSatisfied,
        int timeStepSeconds,
        long dpStatesVisited,
        List<String> notes) {

    public TrafficOptimizationPlan {
        Objects.requireNonNull(method, "method");
        allocations = List.copyOf(Objects.requireNonNull(allocations, "allocations"));
        notes = List.copyOf(Objects.requireNonNull(notes, "notes"));
    }

    public double waitingTimeReductionSeconds() {
        return Math.max(0.0, baselineWaitingTimeSeconds - totalWaitingTimeSeconds);
    }

    public double executionTimeMillis() {
        return executionTimeNanos / 1_000_000.0;
    }
}
