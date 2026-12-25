package com.smartcity.services;

import com.smartcity.algorithms.TrafficOptimizationPlan;
import com.smartcity.domain.enums.CityArea;
import com.smartcity.domain.enums.EmergencyPriority;
import com.smartcity.domain.enums.EmergencyStatus;
import com.smartcity.domain.enums.EmergencyType;
import com.smartcity.domain.enums.TrafficPhase;
import com.smartcity.domain.models.CacheStatistics;
import com.smartcity.domain.models.EmergencyCall;
import com.smartcity.domain.models.Hospital;
import com.smartcity.domain.models.HuffmanMessageRecord;
import com.smartcity.domain.models.TrafficTiming;
import com.smartcity.persistence.json.JsonFileStore;
import com.smartcity.persistence.json.JsonMapperFactory;
import com.smartcity.persistence.json.StorageInitializer;
import com.smartcity.persistence.json.StorageLayout;
import com.smartcity.persistence.repositories.JsonAreaRepository;
import com.smartcity.persistence.repositories.JsonEmergencyRepository;
import com.smartcity.persistence.repositories.JsonHospitalRepository;
import com.smartcity.persistence.repositories.JsonHuffmanMessageRepository;
import com.smartcity.persistence.repositories.JsonPatientRepository;
import com.smartcity.persistence.repositories.JsonRoadHistoryRepository;
import com.smartcity.persistence.repositories.JsonRoadRepository;
import com.smartcity.persistence.repositories.JsonTrafficOptimizationRepository;
import com.smartcity.persistence.repositories.JsonTrafficSignalRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SystemIntegrationTest {

    @TempDir
    Path tempDir;

    @Test
    void crossModuleWorkflowsPersistAndRecoverAcrossRestart() {
        StorageLayout layout = new StorageLayout(tempDir);
        JsonFileStore store = new JsonFileStore(JsonMapperFactory.create());
        new StorageInitializer(layout, store).initialize();

        EmergencyService emergencyService = new EmergencyService(new JsonEmergencyRepository(store, layout));
        EmergencyDispatchService dispatchService = new EmergencyDispatchService(emergencyService);
        HospitalService hospitalService = new HospitalService(
                new JsonHospitalRepository(store, layout),
                new JsonPatientRepository(store, layout));
        PatientService patientService = new PatientService(new JsonPatientRepository(store, layout));
        RoadService roadService = new RoadService(
                new JsonRoadRepository(store, layout),
                new JsonAreaRepository(store, layout),
                new JsonRoadHistoryRepository(store, layout));
        HuffmanService huffmanService = new HuffmanService(new JsonHuffmanMessageRepository(store, layout));
        TrafficSignalService trafficService = new TrafficSignalService(
                new JsonTrafficSignalRepository(store, layout),
                new JsonTrafficOptimizationRepository(store, layout));
        DashboardService dashboard = new DashboardService(
                emergencyService, hospitalService, patientService, roadService, trafficService);

        // 1. Register emergency and dispatch via custom Min-Heap
        EmergencyCall call = emergencyService.create(
                "Ali Khan", "0300-1234567", "Multi-vehicle collision",
                "Gulberg Main Blvd", EmergencyPriority.CRITICAL);
        EmergencyDispatchService freshDispatch = new EmergencyDispatchService(emergencyService);
        EmergencyCall dispatched = freshDispatch.dispatchNext();
        assertEquals(call.callId(), dispatched.callId());
        assertEquals(EmergencyStatus.DISPATCHED, dispatched.status());

        // 2. Register hospital and verify LRU cache miss -> hit -> update -> consistency
        Hospital hospital = hospitalService.registerHospital(
                "City General", CityArea.GULBERG, 100, 20, "042-111-2223");
        assertTrue(hospitalService.findHospital(hospital.hospitalId()).isPresent()); // miss
        assertTrue(hospitalService.findHospital(hospital.hospitalId()).isPresent()); // hit
        CacheStatistics stats = hospitalService.cacheStatistics();
        assertEquals(1L, stats.misses());
        assertEquals(1L, stats.hits());

        hospitalService.updateHospital(
                hospital.hospitalId(), "City General Updated", CityArea.GULBERG, 25,
                "042-111-2223", hospital.status());
        assertEquals("City General Updated",
                hospitalService.findHospital(hospital.hospitalId()).orElseThrow().name());

        // 3. Huffman encode emergency communication
        HuffmanMessageRecord encoded = huffmanService.encode("Critical accident at Gulberg");
        assertEquals("Critical accident at Gulberg",
                huffmanService.decode(encoded.messageId(), encoded.encodedBits()).decodedMessage());

        // 4. Register traffic signals and run Greedy + DP optimization
        trafficService.register("Gulberg Signal", TrafficPhase.GREEN, 30, 450,
                new TrafficTiming(10, 50, 20, 90));
        trafficService.register("Liberty Signal", TrafficPhase.RED, 50, 750,
                new TrafficTiming(10, 50, 20, 90));
        TrafficOptimizationPlan greedy = trafficService.optimizeGreedy(90);
        TrafficOptimizationPlan dp = trafficService.optimizeDynamic(90, 5);
        assertTrue(greedy.constraintsSatisfied());
        assertTrue(dp.constraintsSatisfied());

        // 5. Dashboard reflects live aggregated counts
        DashboardService.DashboardSnapshot snap = dashboard.snapshot();
        assertEquals(1, snap.emergencyCalls());
        assertEquals(1, snap.hospitals());
        assertEquals(2, snap.trafficSignals());

        // 6. Simulate application restart and verify persistence recovery
        HuffmanService reloadedHuffman = new HuffmanService(new JsonHuffmanMessageRepository(store, layout));
        TrafficSignalService reloadedTraffic = new TrafficSignalService(
                new JsonTrafficSignalRepository(store, layout),
                new JsonTrafficOptimizationRepository(store, layout));
        assertEquals("Critical accident at Gulberg",
                reloadedHuffman.decode(encoded.messageId(), encoded.encodedBits()).decodedMessage());
        assertEquals(2, reloadedTraffic.findAll().size());
        assertEquals(2, reloadedTraffic.optimizationHistory().size());
    }
}
