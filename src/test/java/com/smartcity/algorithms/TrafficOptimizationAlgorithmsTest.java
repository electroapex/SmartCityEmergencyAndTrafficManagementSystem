package com.smartcity.algorithms;

import com.smartcity.domain.enums.TrafficPhase;
import com.smartcity.domain.models.TrafficSignal;
import com.smartcity.domain.models.TrafficTiming;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class TrafficOptimizationAlgorithmsTest {

    private final GreedyTrafficOptimizer greedy = new GreedyTrafficOptimizer();
    private final DynamicTrafficOptimizer dp = new DynamicTrafficOptimizer();

    private static TrafficSignal signal(
            String id, TrafficPhase phase, int vehicles, int minG, int maxG, int currentG, int cycle) {
        return new TrafficSignal(
                id,
                "Junction " + id,
                phase,
                vehicles,
                vehicles * 10L,
                new TrafficTiming(minG, maxG, currentG, cycle));
    }

    @Test
    void handlesEmptyInput() {
        TrafficOptimizationPlan greedyPlan = greedy.optimize(List.of(), 60);
        TrafficOptimizationPlan dpPlan = dp.optimize(List.of(), 60, 1);

        assertTrue(greedyPlan.allocations().isEmpty());
        assertTrue(dpPlan.allocations().isEmpty());
        assertTrue(greedyPlan.constraintsSatisfied());
        assertTrue(dpPlan.constraintsSatisfied());
    }

    @Test
    void greedyPrioritizesHigherDemandAndRespectsBounds() {
        List<TrafficSignal> signals = List.of(
                signal("S001", TrafficPhase.GREEN, 10, 10, 40, 15, 60),
                signal("S002", TrafficPhase.RED, 50, 10, 40, 15, 60));

        TrafficOptimizationPlan plan = greedy.optimize(signals, 60);

        assertTrue(plan.constraintsSatisfied());
        assertEquals(60, plan.budgetUsedSeconds());
        int s001 = plan.allocations().stream()
                .filter(a -> a.signalId().equals("S001")).findFirst().orElseThrow().allocatedGreenSeconds();
        int s002 = plan.allocations().stream()
                .filter(a -> a.signalId().equals("S002")).findFirst().orElseThrow().allocatedGreenSeconds();
        assertEquals(40, s002);
        assertEquals(20, s001);
    }

    @Test
    void dpMatchesExhaustiveEnumerationOnSmallDataset() {
        int cycle = 24;
        List<TrafficSignal> signals = List.of(
                signal("S001", TrafficPhase.GREEN, 15, 4, 12, 6, cycle),
                signal("S002", TrafficPhase.YELLOW, 35, 4, 12, 6, cycle),
                signal("S003", TrafficPhase.RED, 20, 4, 12, 6, cycle));

        TrafficOptimizationPlan dpPlan = dp.optimize(signals, cycle, 1);

        double bestExhaustive = Double.POSITIVE_INFINITY;
        for (int g1 = 4; g1 <= 12; g1++) {
            for (int g2 = 4; g2 <= 12; g2++) {
                for (int g3 = 4; g3 <= 12; g3++) {
                    if (g1 + g2 + g3 > cycle) {
                        continue;
                    }
                    double total = TrafficOptimizationModel.weightedWaitingSeconds(signals.get(0), g1, cycle)
                            + TrafficOptimizationModel.weightedWaitingSeconds(signals.get(1), g2, cycle)
                            + TrafficOptimizationModel.weightedWaitingSeconds(signals.get(2), g3, cycle);
                    if (total < bestExhaustive) {
                        bestExhaustive = total;
                    }
                }
            }
        }

        assertTrue(dpPlan.constraintsSatisfied());
        assertEquals(bestExhaustive, dpPlan.totalWaitingTimeSeconds(), 1e-6);
    }

    @Test
    void zeroVehicleDemandProducesZeroWaiting() {
        List<TrafficSignal> signals = List.of(
                signal("S001", TrafficPhase.GREEN, 0, 10, 30, 10, 60),
                signal("S002", TrafficPhase.RED, 0, 10, 30, 10, 60));

        TrafficOptimizationPlan greedyPlan = greedy.optimize(signals, 60);
        TrafficOptimizationPlan dpPlan = dp.optimize(signals, 60, 2);

        assertEquals(0.0, greedyPlan.totalWaitingTimeSeconds(), 1e-9);
        assertEquals(0.0, dpPlan.totalWaitingTimeSeconds(), 1e-9);
    }

    @Test
    void rejectsInfeasibleCycleAndInvalidStep() {
        List<TrafficSignal> signals = List.of(
                signal("S001", TrafficPhase.GREEN, 10, 20, 40, 20, 60),
                signal("S002", TrafficPhase.RED, 20, 20, 40, 20, 60));

        assertThrows(IllegalArgumentException.class, () -> greedy.optimize(signals, 30));
        assertThrows(IllegalArgumentException.class, () -> dp.optimize(signals, 30, 1));
        assertThrows(IllegalArgumentException.class, () -> dp.optimize(signals, 60, 0));
    }

    @Test
    void highDemandComparisonProducesValidPlans() {
        List<TrafficSignal> signals = List.of(
                signal("S001", TrafficPhase.GREEN, 200, 15, 60, 20, 120),
                signal("S002", TrafficPhase.RED, 450, 15, 60, 20, 120),
                signal("S003", TrafficPhase.ALL_RED, 120, 10, 40, 15, 120));

        TrafficOptimizationPlan greedyPlan = greedy.optimize(signals, 120);
        TrafficOptimizationPlan dpPlan = dp.optimize(signals, 120, 5);

        assertTrue(greedyPlan.constraintsSatisfied());
        assertTrue(dpPlan.constraintsSatisfied());
        assertTrue(dpPlan.totalWaitingTimeSeconds() <= greedyPlan.baselineWaitingTimeSeconds());
        assertTrue(greedyPlan.totalWaitingTimeSeconds() <= greedyPlan.baselineWaitingTimeSeconds());
    }
}
