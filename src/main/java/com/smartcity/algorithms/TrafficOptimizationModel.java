package com.smartcity.algorithms;

import com.smartcity.domain.models.TrafficSignal;

import java.util.Comparator;
import java.util.List;
import java.util.Objects;

/**
 * Shared mathematical model for traffic signal timing optimization.
 *
 * <p>Objective: minimize total weighted waiting time across all movements
 * sharing a cycle budget {@code C}:
 * <pre>
 *   W = sum_i ( V_i * D_i(g_i) )
 *   D_i(g_i) = max(0, ((C - g_i) / 2.0) * (1 + r_i / 60.0))
 * </pre>
 * where {@code V_i} is vehicle count, {@code g_i} is allocated green time in
 * seconds, and {@code r_i} is arrival rate in vehicles per minute (estimated
 * from {@code V_i} when not separately provided).</p>
 *
 * <p>Assumptions and limitations: this is a simplified linear-red-time delay
 * model that ignores stochastic arrivals, saturation flow curves, platoon
 * coordination, and yellow/all-red clearance losses beyond the cycle budget.</p>
 */
public final class TrafficOptimizationModel {

    private TrafficOptimizationModel() {
    }

    public static List<TrafficSignal> orderByPhaseAndId(List<TrafficSignal> signals) {
        Objects.requireNonNull(signals, "signals");
        return signals.stream()
                .sorted(Comparator.comparingInt((TrafficSignal s) -> s.currentPhase().sequenceOrder())
                        .thenComparing(TrafficSignal::signalId))
                .toList();
    }

    /**
     * Estimated arrival rate (vehicles per minute) derived from queued count.
     */
    public static double arrivalRatePerMinute(TrafficSignal signal) {
        Objects.requireNonNull(signal, "signal");
        return signal.vehicleCount() * 0.5;
    }

    /**
     * Estimated average waiting time per vehicle (seconds) for one signal.
     */
    public static double estimatedWaitingSeconds(
            TrafficSignal signal, int greenSeconds, int cycleSeconds) {
        Objects.requireNonNull(signal, "signal");
        if (cycleSeconds <= 0) {
            throw new IllegalArgumentException("cycleSeconds must be positive");
        }
        double effectiveRed = Math.max(0.0, cycleSeconds - greenSeconds);
        double arrivalFactor = 1.0 + (arrivalRatePerMinute(signal) / 60.0);
        return Math.max(0.0, (effectiveRed / 2.0) * arrivalFactor);
    }

    /**
     * Total weighted waiting time contribution {@code V_i * D_i(g_i)}.
     */
    public static double weightedWaitingSeconds(
            TrafficSignal signal, int greenSeconds, int cycleSeconds) {
        if (signal.vehicleCount() == 0) {
            return 0.0;
        }
        return signal.vehicleCount() * estimatedWaitingSeconds(signal, greenSeconds, cycleSeconds);
    }

    /**
     * Estimated number of vehicles cleared during {@code greenSeconds}.
     * Assumes a baseline saturation flow of 0.5 vehicles/second.
     */
    public static int vehiclesCleared(TrafficSignal signal, int greenSeconds) {
        int capacity = Math.max(0, greenSeconds / 2);
        return Math.min(signal.vehicleCount(), capacity);
    }

    /**
     * Marginal waiting-time reduction per additional second of green time.
     */
    public static double marginalBenefitPerSecond(TrafficSignal signal) {
        if (signal.vehicleCount() == 0) {
            return 0.0;
        }
        double arrivalFactor = 1.0 + (arrivalRatePerMinute(signal) / 60.0);
        return signal.vehicleCount() * 0.5 * arrivalFactor;
    }

    public static void validateCycleFeasibility(List<TrafficSignal> signals, int cycleSeconds) {
        Objects.requireNonNull(signals, "signals");
        if (cycleSeconds <= 0) {
            throw new IllegalArgumentException("cycleSeconds must be positive");
        }
        int minSum = signals.stream().mapToInt(TrafficSignal::minimumGreenSeconds).sum();
        if (minSum > cycleSeconds) {
            throw new IllegalArgumentException(
                    "Cycle duration (" + cycleSeconds + "s) is smaller than sum of minimum greens ("
                            + minSum + "s)");
        }
    }

    public static boolean constraintsSatisfied(List<SignalAllocation> allocations, int cycleSeconds) {
        int sum = 0;
        for (SignalAllocation allocation : allocations) {
            if (allocation.allocatedGreenSeconds() < allocation.minimumGreenSeconds()
                    || allocation.allocatedGreenSeconds() > allocation.maximumGreenSeconds()) {
                return false;
            }
            if (allocation.estimatedWaitingSeconds() < 0 || allocation.totalWaitingSeconds() < 0) {
                return false;
            }
            sum += allocation.allocatedGreenSeconds();
        }
        return sum <= cycleSeconds;
    }

    public static double baselineTotalWaiting(List<TrafficSignal> signals, int cycleSeconds) {
        double total = 0.0;
        for (TrafficSignal signal : signals) {
            total += weightedWaitingSeconds(signal, signal.currentGreenSeconds(), cycleSeconds);
        }
        return total;
    }

    public static SignalAllocation toAllocation(
            TrafficSignal signal, int allocatedGreenSeconds, int cycleSeconds) {
        double estWait = estimatedWaitingSeconds(signal, allocatedGreenSeconds, cycleSeconds);
        double totalWait = signal.vehicleCount() == 0 ? 0.0 : signal.vehicleCount() * estWait;
        int cleared = vehiclesCleared(signal, allocatedGreenSeconds);
        return new SignalAllocation(
                signal.signalId(),
                signal.location(),
                signal.currentPhase(),
                signal.vehicleCount(),
                signal.currentGreenSeconds(),
                allocatedGreenSeconds,
                signal.minimumGreenSeconds(),
                signal.maximumGreenSeconds(),
                estWait,
                totalWait,
                cleared);
    }
}
