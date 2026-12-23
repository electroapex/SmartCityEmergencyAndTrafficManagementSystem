package com.smartcity.domain.models;

import com.smartcity.domain.enums.TrafficPhase;
import org.junit.jupiter.api.Test;

import java.time.Instant;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class TrafficModelsTest {

    @Test
    void timingValidatesBounds() {
        TrafficTiming timing = new TrafficTiming(10, 60, 30);

        assertEquals(50, timing.greenRangeSeconds());
        assertEquals(40, timing.withCurrentGreenSeconds(40).currentGreenSeconds());

        assertThrows(IllegalArgumentException.class, () -> new TrafficTiming(0, 60, 30));
        assertThrows(IllegalArgumentException.class, () -> new TrafficTiming(10, 5, 7));
        assertThrows(IllegalArgumentException.class, () -> new TrafficTiming(10, 60, 5));
        assertThrows(IllegalArgumentException.class, () -> new TrafficTiming(10, 60, 70));
    }

    @Test
    void signalExposesTimingAndMeasurements() {
        TrafficSignal signal = new TrafficSignal(
                "S-001", "Gulberg Junction", TrafficPhase.GREEN, 12, 90,
                new TrafficTiming(10, 60, 30));

        assertEquals(10, signal.minimumGreenSeconds());
        assertEquals(60, signal.maximumGreenSeconds());
        assertEquals(30, signal.currentGreenSeconds());
        assertEquals(7.5, signal.averageWaitingSecondsPerVehicle(), 1.0e-9);
        assertEquals(0.0, new TrafficSignal(
                "S-002", "Empty Junction", TrafficPhase.RED, 0, 0,
                new TrafficTiming(10, 60, 30)).averageWaitingSecondsPerVehicle(), 1.0e-9);

        assertThrows(IllegalArgumentException.class, () -> new TrafficSignal(
                "S-001", " ", TrafficPhase.GREEN, 12, 90, new TrafficTiming(10, 60, 30)));
        assertThrows(IllegalArgumentException.class, () -> new TrafficSignal(
                "S-001", "Junction", TrafficPhase.GREEN, -1, 90, new TrafficTiming(10, 60, 30)));
        assertThrows(IllegalArgumentException.class, () -> new TrafficSignal(
                "S-001", "Junction", TrafficPhase.GREEN, 12, -1, new TrafficTiming(10, 60, 30)));
    }

    @Test
    void signalUpdatesReturnNewInstances() {
        TrafficSignal original = new TrafficSignal(
                "S-001", "Gulberg Junction", TrafficPhase.GREEN, 12, 90,
                new TrafficTiming(10, 60, 30));

        TrafficSignal red = original.withPhase(TrafficPhase.RED);
        TrafficSignal measured = original.withMeasurements(20, 120);
        TrafficSignal retimed = original.withTiming(new TrafficTiming(5, 50, 25));

        assertEquals(TrafficPhase.GREEN, original.currentPhase());
        assertEquals(TrafficPhase.RED, red.currentPhase());
        assertEquals(20, measured.vehicleCount());
        assertEquals(120, measured.waitingTimeSeconds());
        assertEquals(25, retimed.currentGreenSeconds());
    }

    @Test
    void optimizationResultValidatesAndComputesDelta() {
        TrafficOptimizationResult result = new TrafficOptimizationResult(
                "S-001",
                new TrafficTiming(10, 60, 20),
                new TrafficTiming(10, 60, 35),
                18,
                42.5,
                Instant.parse("2026-12-23T15:00:00Z"));

        assertEquals(15, result.greenTimeDeltaSeconds());
        assertTrue(result.isImprovement());

        assertThrows(IllegalArgumentException.class, () -> new TrafficOptimizationResult(
                "S-001", new TrafficTiming(10, 60, 20), new TrafficTiming(10, 60, 35),
                -1, 42.5, Instant.now()));
        assertThrows(IllegalArgumentException.class, () -> new TrafficOptimizationResult(
                "S-001", new TrafficTiming(10, 60, 20), new TrafficTiming(10, 60, 35),
                18, -1, Instant.now()));
        assertThrows(IllegalArgumentException.class, () -> new TrafficOptimizationResult(
                "S-001", new TrafficTiming(10, 60, 20), new TrafficTiming(10, 60, 35),
                18, Double.NaN, Instant.now()));
    }

    @Test
    void trafficPhaseReportsWhetherVehiclesMayMove() {
        assertTrue(TrafficPhase.GREEN.permitsTraffic());
        assertFalse(TrafficPhase.RED.permitsTraffic());
        assertFalse(TrafficPhase.ALL_RED.permitsTraffic());
    }
}
