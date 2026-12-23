package com.smartcity.services;

import com.smartcity.common.exceptions.DomainRuleException;
import com.smartcity.domain.enums.CityArea;
import com.smartcity.domain.enums.EmergencyPriority;
import com.smartcity.domain.enums.EmergencyStatus;
import com.smartcity.domain.enums.PatientStatus;
import com.smartcity.domain.enums.RoadStatus;
import com.smartcity.domain.enums.TrafficPhase;
import com.smartcity.domain.models.EmergencyCall;
import com.smartcity.domain.models.Hospital;
import com.smartcity.domain.models.Patient;
import com.smartcity.domain.models.Road;
import com.smartcity.domain.models.TrafficSignal;
import com.smartcity.domain.models.TrafficTiming;
import com.smartcity.persistence.json.JsonFileStore;
import com.smartcity.persistence.json.JsonMapperFactory;
import com.smartcity.persistence.json.StorageLayout;
import com.smartcity.persistence.repositories.EmergencyRepository;
import com.smartcity.persistence.repositories.HospitalRepository;
import com.smartcity.persistence.repositories.JsonEmergencyRepository;
import com.smartcity.persistence.repositories.JsonHospitalRepository;
import com.smartcity.persistence.repositories.JsonPatientRepository;
import com.smartcity.persistence.repositories.JsonRoadRepository;
import com.smartcity.persistence.repositories.JsonTrafficSignalRepository;
import com.smartcity.persistence.repositories.PatientRepository;
import com.smartcity.persistence.repositories.RoadRepository;
import com.smartcity.persistence.repositories.TrafficSignalRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class DomainServicesTest {

    @TempDir
    Path tempDirectory;

    private EmergencyService emergencies;
    private HospitalService hospitals;
    private PatientService patients;
    private RoadService roads;
    private TrafficSignalService signals;
    private DashboardService dashboard;

    @BeforeEach
    void setUp() {
        StorageLayout layout = new StorageLayout(tempDirectory.resolve("data"));
        JsonFileStore fileStore = new JsonFileStore(JsonMapperFactory.create());

        EmergencyRepository emergencyRepository = new JsonEmergencyRepository(fileStore, layout);
        HospitalRepository hospitalRepository = new JsonHospitalRepository(fileStore, layout);
        PatientRepository patientRepository = new JsonPatientRepository(fileStore, layout);
        RoadRepository roadRepository = new JsonRoadRepository(fileStore, layout);
        TrafficSignalRepository signalRepository = new JsonTrafficSignalRepository(fileStore, layout);

        emergencies = new EmergencyService(emergencyRepository);
        hospitals = new HospitalService(hospitalRepository, patientRepository);
        patients = new PatientService(patientRepository);
        roads = new RoadService(roadRepository);
        signals = new TrafficSignalService(signalRepository);
        dashboard = new DashboardService(emergencies, hospitals, patients, roads, signals);
    }

    @Test
    void emergencyLifecycleAndSequentialIds() {
        EmergencyCall first = emergencies.create(
                "Ali", "0300-1234567", "Chest pain", "Main St", EmergencyPriority.CRITICAL);

        assertEquals("EM-001", first.callId());
        assertEquals(EmergencyStatus.PENDING, first.status());
        assertEquals(EmergencyStatus.DISPATCHED, emergencies.dispatch(first.callId()).status());
        assertEquals(EmergencyStatus.CANCELLED, emergencies.cancel(first.callId()).status());
        assertTrue(emergencies.findHistory().stream().anyMatch(call -> call.callId().equals("EM-001")));

        EmergencyCall second = emergencies.create(
                "Sara", "0301-7654321", "Fire", "Harbor Rd", EmergencyPriority.SERIOUS);
        assertEquals("EM-002", second.callId());
    }

    @Test
    void emergencyRejectsTerminalTransitions() {
        EmergencyCall call = emergencies.create(
                "Ali", "0300-1234567", "Chest pain", "Main St", EmergencyPriority.CRITICAL);
        emergencies.cancel(call.callId());

        assertThrows(DomainRuleException.class, () -> emergencies.dispatch(call.callId()));
    }

    @Test
    void hospitalRegistrationAndSearch() {
        Hospital gulberg = hospitals.register(
                "City General", CityArea.GULBERG, 10, 2, "042-1234567");
        hospitals.register("DHA Care", CityArea.DHA, 5, 1, "042-7654321");

        assertEquals("H-001", gulberg.hospitalId());
        assertEquals(10, gulberg.availableBeds());
        assertEquals(1, hospitals.search("city", null).size());
        assertEquals(1, hospitals.search("", CityArea.DHA).size());
        assertEquals(2, hospitals.findAcceptingPatients().size());
    }

    @Test
    void patientRegistrationStartsInactive() {
        Patient patient = patients.register("Sara", 7, "H-001");

        assertEquals("P-0001", patient.patientId());
        assertEquals(PatientStatus.REGISTERED, patient.status());
        assertFalse(patient.status().isActive());
        assertTrue(patients.findActive().isEmpty());
    }

    @Test
    void roadLifecycle() {
        Road road = roads.add(CityArea.GULBERG, CityArea.DHA, 12.5, 20, false, 1.2);

        assertEquals("R-001", road.roadId());
        assertEquals(RoadStatus.OPEN, road.status());
        assertEquals(RoadStatus.CLOSED, roads.close(road.roadId()).status());
        assertEquals(RoadStatus.OPEN, roads.reopen(road.roadId()).status());
    }

    @Test
    void trafficSignalRegistration() {
        TrafficSignal signal = signals.register(
                "Gulberg Junction", TrafficPhase.GREEN, 10, 30, new TrafficTiming(10, 60, 30));

        assertEquals("S-001", signal.signalId());
        assertEquals(1, signals.findAll().size());
    }

    @Test
    void dashboardAggregatesLiveState() {
        emergencies.create(
                "Ali", "0300-1234567", "Chest pain", "Main St", EmergencyPriority.CRITICAL);
        hospitals.register("City General", CityArea.GULBERG, 10, 2, "042-1234567");
        patients.register("Sara", 7, "H-001");
        Road road = roads.add(CityArea.GULBERG, CityArea.DHA, 12.5, 20, false, null);
        roads.close(road.roadId());
        signals.register("Gulberg Junction", TrafficPhase.GREEN, 10, 30,
                new TrafficTiming(10, 60, 30));

        DashboardService.DashboardSnapshot snapshot = dashboard.snapshot();

        assertEquals(1, snapshot.emergencyCalls());
        assertEquals(1, snapshot.activeEmergencies());
        assertEquals(1, snapshot.hospitals());
        assertEquals(10, snapshot.availableBeds());
        assertEquals(10, snapshot.totalBeds());
        assertEquals(1, snapshot.patients());
        assertEquals(1, snapshot.roads());
        assertEquals(1, snapshot.roadClosures());
        assertEquals(1, snapshot.trafficSignals());
        assertFalse(snapshot.recentActivity().get(0).equals("No recent activity"));
    }
}
