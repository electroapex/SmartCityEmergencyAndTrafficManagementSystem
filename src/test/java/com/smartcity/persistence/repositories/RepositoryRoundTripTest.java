package com.smartcity.persistence.repositories;

import com.smartcity.domain.enums.CityArea;
import com.smartcity.domain.enums.EmergencyPriority;
import com.smartcity.domain.enums.EmergencyStatus;
import com.smartcity.domain.enums.HospitalStatus;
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
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.time.Instant;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class RepositoryRoundTripTest {

    private static final Instant TIMESTAMP = Instant.parse("2026-12-23T10:00:00Z");

    @TempDir
    Path tempDirectory;

    private JsonFileStore fileStore;
    private StorageLayout layout;

    @BeforeEach
    void setUp() {
        fileStore = new JsonFileStore(JsonMapperFactory.create());
        layout = new StorageLayout(tempDirectory.resolve("data"));
    }

    @Test
    void emergencyRepositoryPersistsAndFilters() {
        JsonEmergencyRepository repository = new JsonEmergencyRepository(fileStore, layout);
        repository.save(call("EM-001", EmergencyStatus.PENDING, EmergencyPriority.CRITICAL));
        repository.save(call("EM-002", EmergencyStatus.DISPATCHED, EmergencyPriority.SERIOUS));

        JsonEmergencyRepository reopened = new JsonEmergencyRepository(fileStore, layout);
        assertEquals(2, reopened.findAll().size());
        assertEquals(1, reopened.findByStatus(EmergencyStatus.PENDING).size());
        assertEquals(1, reopened.findByPriority(EmergencyPriority.CRITICAL).size());

        reopened.update(call("EM-001", EmergencyStatus.COMPLETED, EmergencyPriority.CRITICAL));
        assertEquals(1, reopened.findByStatus(EmergencyStatus.COMPLETED).size());
        assertTrue(reopened.deleteById("EM-002"));
        assertEquals(1, reopened.count());
    }

    @Test
    void hospitalRepositoryPersistsAndFilters() {
        JsonHospitalRepository repository = new JsonHospitalRepository(fileStore, layout);
        repository.save(hospital("H-001", CityArea.GULBERG, 20, 5, HospitalStatus.OPERATIONAL));
        repository.save(hospital("H-002", CityArea.DHA, 30, 0, HospitalStatus.CLOSED));

        JsonHospitalRepository reopened = new JsonHospitalRepository(fileStore, layout);
        assertEquals(2, reopened.findAll().size());
        assertEquals(1, reopened.findByArea(CityArea.GULBERG).size());
        assertEquals(1, reopened.findAcceptingPatients().size());
        assertEquals("H-001", reopened.findAcceptingPatients().get(0).hospitalId());
    }

    @Test
    void patientRepositoryPersistsAndFilters() {
        JsonPatientRepository repository = new JsonPatientRepository(fileStore, layout);
        repository.save(patient("P-001", "H-001", PatientStatus.ADMITTED));
        repository.save(patient("P-002", "H-002", PatientStatus.DISCHARGED));

        JsonPatientRepository reopened = new JsonPatientRepository(fileStore, layout);
        assertEquals(2, reopened.findAll().size());
        assertEquals(1, reopened.findByHospitalId("H-001").size());
        assertEquals(1, reopened.findByStatus(PatientStatus.DISCHARGED).size());
    }

    @Test
    void roadRepositoryPersistsAndFilters() {
        JsonRoadRepository repository = new JsonRoadRepository(fileStore, layout);
        repository.save(Road.bidirectional(
                "R-001", CityArea.GULBERG, CityArea.DHA, 12.5, 20, RoadStatus.OPEN, 1.2));
        repository.save(Road.oneWay(
                "R-002", CityArea.MODEL_TOWN, CityArea.JOHAR_TOWN, 8.0, 15, RoadStatus.CLOSED, null));

        JsonRoadRepository reopened = new JsonRoadRepository(fileStore, layout);
        assertEquals(2, reopened.findAll().size());
        assertEquals(1, reopened.findByStatus(RoadStatus.CLOSED).size());
        assertEquals(1, reopened.findByArea(CityArea.GULBERG).size());
        assertEquals(1, reopened.findByArea(CityArea.JOHAR_TOWN).size());
    }

    @Test
    void trafficSignalRepositoryPersistsAndFilters() {
        JsonTrafficSignalRepository repository = new JsonTrafficSignalRepository(fileStore, layout);
        repository.save(signal("S-001", TrafficPhase.GREEN));
        repository.save(signal("S-002", TrafficPhase.RED));

        JsonTrafficSignalRepository reopened = new JsonTrafficSignalRepository(fileStore, layout);
        assertEquals(2, reopened.findAll().size());
        assertEquals(1, reopened.findByPhase(TrafficPhase.GREEN).size());
        assertEquals("S-001", reopened.findByPhase(TrafficPhase.GREEN).get(0).signalId());
    }

    private static EmergencyCall call(
            String id, EmergencyStatus status, EmergencyPriority priority) {
        return new EmergencyCall(
                id, "Ali Khan", "0300-1234567", "Chest pain", "Main St 12",
                priority, TIMESTAMP, status);
    }

    private static Hospital hospital(
            String id, CityArea area, int totalBeds, int availableBeds, HospitalStatus status) {
        return new Hospital(
                id, "Hospital " + id, area, totalBeds, availableBeds,
                Math.min(5, totalBeds), "042-1234567", status);
    }

    private static Patient patient(String id, String hospitalId, PatientStatus status) {
        return new Patient(
                id, "Patient " + id, 6, hospitalId, TIMESTAMP, status);
    }

    private static TrafficSignal signal(String id, TrafficPhase phase) {
        return new TrafficSignal(
                id, "Junction " + id, phase, 10, 45, new TrafficTiming(10, 60, 30));
    }
}
