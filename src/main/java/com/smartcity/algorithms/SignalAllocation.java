package com.smartcity.algorithms;

import com.smartcity.domain.enums.TrafficPhase;

import java.util.Objects;

/**
 * Computed green-time allocation and waiting-time estimate for one signal.
 */
public record SignalAllocation(
        String signalId,
        String location,
        TrafficPhase phase,
        int vehicleCount,
        int previousGreenSeconds,
        int allocatedGreenSeconds,
        int minimumGreenSeconds,
        int maximumGreenSeconds,
        double estimatedWaitingSeconds,
        double totalWaitingSeconds,
        int vehiclesCleared) {

    public SignalAllocation {
        Objects.requireNonNull(signalId, "signalId");
        Objects.requireNonNull(location, "location");
        Objects.requireNonNull(phase, "phase");
    }

    public int greenDeltaSeconds() {
        return allocatedGreenSeconds - previousGreenSeconds;
    }
}
