package com.smartcity.algorithms;

import com.smartcity.domain.models.TrafficSignal;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Objects;

/**
 * Dynamic Programming traffic signal timing optimizer.
 *
 * <p>Discretization: green durations are evaluated in steps of
 * {@code timeStepSeconds} (default 1 second). Smaller steps improve accuracy
 * at higher time/memory cost.</p>
 *
 * <p>DP formulation:
 * <ul>
 *   <li>State: {@code dp[i][b]} = minimum total weighted waiting time for the
 *       first {@code i} signals using {@code b} seconds of cycle budget.</li>
 *   <li>Base case: {@code dp[0][b] = 0} for all {@code 0 <= b <= cycleSeconds}.</li>
 *   <li>Transition: {@code dp[i][b] = min_{g in [min_i, max_i] step s, g <= b}
 *       (dp[i-1][b - g] + cost(i, g))}.</li>
 *   <li>Reconstruction: backtrack {@code choice[i][b]} from the best feasible
 *       final budget {@code b <= cycleSeconds}.</li>
 * </ul>
 * </p>
 *
 * <p>Time complexity: {@code O(n * (C/s) * (R/s))} where {@code n} is signal
 * count, {@code C} is cycle duration, {@code R} is max green range, and
 * {@code s} is {@code timeStepSeconds}. Space complexity:
 * {@code O(n * (C/s))}.</p>
 */
public final class DynamicTrafficOptimizer {

    private static final double INF = Double.POSITIVE_INFINITY;

    public TrafficOptimizationPlan optimize(List<TrafficSignal> signals, int cycleSeconds) {
        return optimize(signals, cycleSeconds, 1);
    }

    public TrafficOptimizationPlan optimize(
            List<TrafficSignal> signals, int cycleSeconds, int timeStepSeconds) {
        Objects.requireNonNull(signals, "signals");
        if (timeStepSeconds <= 0) {
            throw new IllegalArgumentException("timeStepSeconds must be positive");
        }
        long startedAt = System.nanoTime();
        if (signals.isEmpty()) {
            return new TrafficOptimizationPlan(
                    "DP", List.of(), 0.0, 0.0, cycleSeconds, 0,
                    System.nanoTime() - startedAt, true, timeStepSeconds, 0L,
                    List.of("No traffic signals registered."));
        }
        TrafficOptimizationModel.validateCycleFeasibility(signals, cycleSeconds);

        List<TrafficSignal> ordered = TrafficOptimizationModel.orderByPhaseAndId(signals);
        double baseline = TrafficOptimizationModel.baselineTotalWaiting(ordered, cycleSeconds);
        int n = ordered.size();

        double[][] dp = new double[n + 1][cycleSeconds + 1];
        int[][] choice = new int[n + 1][cycleSeconds + 1];
        for (double[] row : dp) {
            Arrays.fill(row, INF);
        }
        Arrays.fill(dp[0], 0.0);

        long statesVisited = 0L;
        for (int i = 1; i <= n; i++) {
            TrafficSignal signal = ordered.get(i - 1);
            int minG = signal.minimumGreenSeconds();
            int maxG = signal.maximumGreenSeconds();
            for (int b = minG; b <= cycleSeconds; b++) {
                statesVisited++;
                double best = INF;
                int bestG = minG;
                for (int g = minG; g <= maxG && g <= b; g += timeStepSeconds) {
                    double prev = dp[i - 1][b - g];
                    if (prev == INF) {
                        continue;
                    }
                    double candidate = prev + TrafficOptimizationModel.weightedWaitingSeconds(
                            signal, g, cycleSeconds);
                    if (candidate < best) {
                        best = candidate;
                        bestG = g;
                    }
                }
                // Ensure the upper bound maxG is always considered when not aligned to step
                if (maxG <= b && (maxG - minG) % timeStepSeconds != 0) {
                    double prev = dp[i - 1][b - maxG];
                    if (prev != INF) {
                        double candidate = prev + TrafficOptimizationModel.weightedWaitingSeconds(
                                signal, maxG, cycleSeconds);
                        if (candidate < best) {
                            best = candidate;
                            bestG = maxG;
                        }
                    }
                }
                dp[i][b] = best;
                choice[i][b] = bestG;
            }
        }

        // Select the best feasible total budget (prefer higher usage on exact ties)
        int bestBudget = 0;
        double bestTotal = INF;
        for (int b = 0; b <= cycleSeconds; b++) {
            if (dp[n][b] < bestTotal || (dp[n][b] == bestTotal && dp[n][b] < INF)) {
                bestTotal = dp[n][b];
                bestBudget = b;
            }
        }

        int[] greens = new int[n];
        int remaining = bestBudget;
        for (int i = n; i >= 1; i--) {
            int g = choice[i][remaining];
            greens[i - 1] = g;
            remaining -= g;
        }

        List<SignalAllocation> allocations = new ArrayList<>(n);
        double totalWaiting = 0.0;
        int used = 0;
        for (int i = 0; i < n; i++) {
            SignalAllocation alloc = TrafficOptimizationModel.toAllocation(
                    ordered.get(i), greens[i], cycleSeconds);
            allocations.add(alloc);
            totalWaiting += alloc.totalWaitingSeconds();
            used += greens[i];
        }

        boolean valid = TrafficOptimizationModel.constraintsSatisfied(allocations, cycleSeconds);
        long elapsed = System.nanoTime() - startedAt;
        return new TrafficOptimizationPlan(
                "DP",
                allocations,
                totalWaiting,
                baseline,
                cycleSeconds,
                used,
                elapsed,
                valid,
                timeStepSeconds,
                statesVisited,
                List.of("Exact DP over cycle budget with step=" + timeStepSeconds + "s."));
    }
}
