package com.smartcity.services;

import com.smartcity.algorithms.TrafficOptimizationPlan;
import com.smartcity.domain.enums.TrafficPhase;
import com.smartcity.domain.models.TrafficSignal;
import com.smartcity.domain.models.TrafficTiming;
import com.smartcity.persistence.json.JsonFileStore;
import com.smartcity.persistence.json.JsonMapperFactory;
import com.smartcity.persistence.json.StorageLayout;
import com.smartcity.persistence.repositories.JsonTrafficOptimizationRepository;
import com.smartcity.persistence.repositories.JsonTrafficSignalRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class TrafficSignalServiceTest {

    @TempDir
    Path tempDir;

    @Test
    void persistsSignalsUpdatesAndOptimizationHistoryAcrossRestart() {
        StorageLayout layout = new StorageLayout(tempDir);
        JsonFileStore store = new JsonFileStore(JsonMapperFactory.create());

        TrafficSignalService service = new TrafficSignalService(
                new JsonTrafficSignalRepository(store, layout),
                new JsonTrafficOptimizationRepository(store, layout));

        TrafficSignal s1 = service.register("Main Blvd", TrafficPhase.GREEN, 20, 300,
                new TrafficTiming(10, 50, 20, 90));
        service.register("Canal Rd", TrafficPhase.RED, 40, 600,
                new TrafficTiming(10, 50, 20, 90));

        TrafficSignal updated = service.updateDemand(s1.signalId(), 30, 450);
        assertEquals(30, updated.vehicleCount());

        TrafficOptimizationPlan greedyPlan = service.optimizeGreedy(90);
        TrafficOptimizationPlan dpPlan = service.optimizeDynamic(90, 5);
        assertTrue(greedyPlan.constraintsSatisfied());
        assertTrue(dpPlan.constraintsSatisfied());

        // Reload from disk in a fresh service instance
        TrafficSignalService reloaded = new TrafficSignalService(
                new JsonTrafficSignalRepository(store, layout),
                new JsonTrafficOptimizationRepository(store, layout));

        assertEquals(2, reloaded.findAll().size());
        assertEquals(2, reloaded.optimizationHistory().size());
        assertTrue(reloaded.lastOptimization().isPresent());
    }
}
