package com.smartcity.algorithms;

import com.smartcity.domain.models.TrafficSignal;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Greedy traffic signal timing optimizer.
 *
 * <p>Selection rule: reserve each signal's minimum green duration first, then
 * sort signals by descending marginal waiting-time reduction per extra second
 * ({@link TrafficOptimizationModel#marginalBenefitPerSecond(TrafficSignal)})
 * and greedily grant each signal up to its maximum green duration while cycle
 * budget remains.</p>
 *
 * <p>Time complexity: {@code O(n log n)} for sorting {@code n} signals plus
 * {@code O(n)} allocation pass. Space complexity: {@code O(n)}.</p>
 *
 * <p>Why greedy may not be globally optimal: local marginal-benefit ranking
 * ignores discrete budget packing constraints when a different step size or
 * non-linear delay curve is used; in those cases Dynamic Programming finds a
 * strictly better combination.</p>
 */
public final class GreedyTrafficOptimizer {

    public TrafficOptimizationPlan optimize(List<TrafficSignal> signals, int cycleSeconds) {
        Objects.requireNonNull(signals, "signals");
        long startedAt = System.nanoTime();
        if (signals.isEmpty()) {
            return new TrafficOptimizationPlan(
                    "GREEDY", List.of(), 0.0, 0.0, cycleSeconds, 0,
                    System.nanoTime() - startedAt, true, 1, 0L,
                    List.of("No traffic signals registered."));
        }
        TrafficOptimizationModel.validateCycleFeasibility(signals, cycleSeconds);

        List<TrafficSignal> ordered = TrafficOptimizationModel.orderByPhaseAndId(signals);
        double baseline = TrafficOptimizationModel.baselineTotalWaiting(ordered, cycleSeconds);

        Map<String, Integer> allocated = new HashMap<>();
        int used = 0;
        for (TrafficSignal signal : ordered) {
            allocated.put(signal.signalId(), signal.minimumGreenSeconds());
            used += signal.minimumGreenSeconds();
        }
        int remaining = cycleSeconds - used;

        List<TrafficSignal> byBenefit = new ArrayList<>(ordered);
        byBenefit.sort(Comparator.comparingDouble(TrafficOptimizationModel::marginalBenefitPerSecond)
                .reversed()
                .thenComparing(Comparator.comparingInt(TrafficSignal::vehicleCount).reversed())
                .thenComparingInt(s -> s.currentPhase().sequenceOrder())
                .thenComparing(TrafficSignal::signalId));

        for (TrafficSignal signal : byBenefit) {
            if (remaining <= 0) {
                break;
            }
            int headroom = signal.maximumGreenSeconds() - allocated.get(signal.signalId());
            if (headroom <= 0) {
                continue;
            }
            int grant = Math.min(headroom, remaining);
            allocated.put(signal.signalId(), allocated.get(signal.signalId()) + grant);
            remaining -= grant;
            used += grant;
        }

        List<SignalAllocation> allocations = new ArrayList<>(ordered.size());
        double totalWaiting = 0.0;
        for (TrafficSignal signal : ordered) {
            SignalAllocation alloc = TrafficOptimizationModel.toAllocation(
                    signal, allocated.get(signal.signalId()), cycleSeconds);
            allocations.add(alloc);
            totalWaiting += alloc.totalWaitingSeconds();
        }

        boolean valid = TrafficOptimizationModel.constraintsSatisfied(allocations, cycleSeconds);
        long elapsed = System.nanoTime() - startedAt;
        return new TrafficOptimizationPlan(
                "GREEDY",
                allocations,
                totalWaiting,
                baseline,
                cycleSeconds,
                used,
                elapsed,
                valid,
                1,
                0L,
                List.of("Allocated minimum greens, then remaining budget by descending marginal benefit."));
    }
}
