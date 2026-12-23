package com.smartcity.domain.models;

import com.smartcity.common.utilities.DomainValidation;
import com.smartcity.domain.enums.TrafficPhase;

import java.util.Objects;

/**
 * A traffic signal and its latest measurements.
 *
 * <p>Timing bounds are owned by {@link TrafficTiming}; convenience accessors
 * expose the three green durations directly on the signal.</p>
 */
public record TrafficSignal(
        String signalId,
        String location,
        TrafficPhase currentPhase,
        int vehicleCount,
        long waitingTimeSeconds,
        TrafficTiming timing) {

    public TrafficSignal {
        signalId = DomainValidation.requireIdentifier(signalId, "signalId");
        location = DomainValidation.requireText(location, "location");
        currentPhase = Objects.requireNonNull(currentPhase, "currentPhase");
        vehicleCount = DomainValidation.requireNonNegative(vehicleCount, "vehicleCount");
        waitingTimeSeconds = DomainValidation.requireNonNegative(waitingTimeSeconds, "waitingTimeSeconds");
        timing = Objects.requireNonNull(timing, "timing");
    }

    public int minimumGreenSeconds() {
        return timing.minimumGreenSeconds();
    }

    public int maximumGreenSeconds() {
        return timing.maximumGreenSeconds();
    }

    public int currentGreenSeconds() {
        return timing.currentGreenSeconds();
    }

    /**
     * Average waiting time per queued vehicle, or zero when the road is empty.
     */
    public double averageWaitingSecondsPerVehicle() {
        return vehicleCount == 0 ? 0 : (double) waitingTimeSeconds / vehicleCount;
    }

    public TrafficSignal withPhase(TrafficPhase newPhase) {
        return new TrafficSignal(
                signalId, location, newPhase, vehicleCount, waitingTimeSeconds, timing);
    }

    public TrafficSignal withMeasurements(int newVehicleCount, long newWaitingTimeSeconds) {
        return new TrafficSignal(
                signalId, location, currentPhase, newVehicleCount, newWaitingTimeSeconds, timing);
    }

    public TrafficSignal withTiming(TrafficTiming newTiming) {
        return new TrafficSignal(
                signalId, location, currentPhase, vehicleCount, waitingTimeSeconds, newTiming);
    }
}
