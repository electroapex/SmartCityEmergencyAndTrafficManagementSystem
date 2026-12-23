package com.smartcity.services;

import com.smartcity.common.exceptions.DataAccessException;
import com.smartcity.common.exceptions.DomainRuleException;
import com.smartcity.common.exceptions.EntityNotFoundException;
import com.smartcity.domain.enums.CityArea;
import com.smartcity.domain.enums.HospitalStatus;
import com.smartcity.domain.enums.PatientStatus;
import com.smartcity.domain.models.Hospital;
import com.smartcity.domain.models.Patient;
import com.smartcity.persistence.json.JsonFileStore;
import com.smartcity.persistence.json.JsonMapperFactory;
import com.smartcity.persistence.json.StorageLayout;
import com.smartcity.persistence.repositories.HospitalRepository;
import com.smartcity.persistence.repositories.JsonHospitalRepository;
import com.smartcity.persistence.repositories.JsonPatientRepository;
import com.smartcity.persistence.repositories.PatientRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class HospitalAdmissionServiceTest {

    private static final Instant TIMESTAMP = Instant.parse("2026-12-23T10:00:00Z");

    @TempDir
    Path tempDirectory;

    private HospitalRepository hospitalRepository;
    private PatientRepository patientRepository;
    private HospitalAdmissionService service;

    @BeforeEach
    void setUp() {
        StorageLayout layout = new StorageLayout(tempDirectory.resolve("data"));
        JsonFileStore fileStore = new JsonFileStore(JsonMapperFactory.create());
        hospitalRepository = new JsonHospitalRepository(fileStore, layout);
        patientRepository = new JsonPatientRepository(fileStore, layout);
        service = new HospitalAdmissionService(hospitalRepository, patientRepository);
    }

    @Test
    void admitOccupiesABedAndActivatesThePatient() {
        hospitalRepository.save(hospital("H-001", 3, 2));
        patientRepository.save(patient("P-001", PatientStatus.DISCHARGED, "H-002"));

        Patient admitted = service.admit("H-001", "P-001");

        assertEquals(PatientStatus.ADMITTED, admitted.status());
        assertEquals("H-001", admitted.assignedHospitalId());
        assertEquals(1, hospitalRepository.findById("H-001").orElseThrow().availableBeds());
        assertEquals(PatientStatus.ADMITTED,
                patientRepository.findById("P-001").orElseThrow().status());
    }

    @Test
    void dischargeFreesABed() {
        hospitalRepository.save(hospital("H-001", 3, 1));
        patientRepository.save(patient("P-001", PatientStatus.ADMITTED, "H-001"));

        Patient discharged = service.discharge("H-001", "P-001");

        assertEquals(PatientStatus.DISCHARGED, discharged.status());
        assertEquals(2, hospitalRepository.findById("H-001").orElseThrow().availableBeds());
    }

    @Test
    void transferMovesTheBedBetweenHospitals() {
        hospitalRepository.save(hospital("H-001", 3, 1));
        hospitalRepository.save(hospital("H-002", 5, 2));
        patientRepository.save(patient("P-001", PatientStatus.ADMITTED, "H-001"));

        Patient transferred = service.transfer("H-001", "H-002", "P-001");

        assertEquals("H-002", transferred.assignedHospitalId());
        assertEquals(2, hospitalRepository.findById("H-001").orElseThrow().availableBeds());
        assertEquals(1, hospitalRepository.findById("H-002").orElseThrow().availableBeds());
    }

    @Test
    void rejectsAdmissionWhenTheHospitalIsFull() {
        hospitalRepository.save(hospital("H-001", 3, 0));
        patientRepository.save(patient("P-001", PatientStatus.DISCHARGED, "H-002"));

        assertThrows(DomainRuleException.class, () -> service.admit("H-001", "P-001"));

        assertEquals(0, hospitalRepository.findById("H-001").orElseThrow().availableBeds());
        assertEquals(PatientStatus.DISCHARGED,
                patientRepository.findById("P-001").orElseThrow().status());
    }

    @Test
    void rejectsAdmissionForAnActivePatient() {
        hospitalRepository.save(hospital("H-001", 3, 2));
        patientRepository.save(patient("P-001", PatientStatus.ADMITTED, "H-002"));

        assertThrows(DomainRuleException.class, () -> service.admit("H-001", "P-001"));
    }

    @Test
    void rejectsMissingEntities() {
        assertThrows(EntityNotFoundException.class, () -> service.admit("H-404", "P-001"));
        hospitalRepository.save(hospital("H-001", 3, 2));
        assertThrows(EntityNotFoundException.class, () -> service.admit("H-001", "P-404"));
    }

    @Test
    void rollsBackThePatientWhenTheHospitalUpdateFails() {
        hospitalRepository.save(hospital("H-001", 3, 2));
        patientRepository.save(patient("P-001", PatientStatus.DISCHARGED, "H-002"));
        HospitalRepository failingHospitals = new FailingHospitalRepository(hospitalRepository);
        HospitalAdmissionService failingService =
                new HospitalAdmissionService(failingHospitals, patientRepository);

        assertThrows(DataAccessException.class, () -> failingService.admit("H-001", "P-001"));

        Patient unchanged = patientRepository.findById("P-001").orElseThrow();
        assertEquals(PatientStatus.DISCHARGED, unchanged.status());
        assertEquals("H-002", unchanged.assignedHospitalId());
        assertEquals(2, hospitalRepository.findById("H-001").orElseThrow().availableBeds());
    }

    private static Hospital hospital(String id, int totalBeds, int availableBeds) {
        return new Hospital(
                id, "Hospital " + id, CityArea.GULBERG, totalBeds, availableBeds,
                Math.min(2, totalBeds), "042-1234567", HospitalStatus.OPERATIONAL);
    }

    private static Patient patient(String id, PatientStatus status, String hospitalId) {
        return new Patient(id, "Patient " + id, 7, hospitalId, TIMESTAMP, status);
    }

    /**
     * Delegates everything except {@link #update}, which fails after the
     * patient write has already succeeded.
     */
    private static final class FailingHospitalRepository implements HospitalRepository {

        private final HospitalRepository delegate;

        private FailingHospitalRepository(HospitalRepository delegate) {
            this.delegate = delegate;
        }

        @Override
        public Hospital save(Hospital entity) {
            return delegate.save(entity);
        }

        @Override
        public Optional<Hospital> findById(String id) {
            return delegate.findById(id);
        }

        @Override
        public List<Hospital> findAll() {
            return delegate.findAll();
        }

        @Override
        public Hospital update(Hospital entity) {
            throw new DataAccessException("simulated hospital write failure");
        }

        @Override
        public boolean deleteById(String id) {
            return delegate.deleteById(id);
        }

        @Override
        public boolean existsById(String id) {
            return delegate.existsById(id);
        }

        @Override
        public long count() {
            return delegate.count();
        }

        @Override
        public List<Hospital> findByArea(CityArea area) {
            return delegate.findByArea(area);
        }

        @Override
        public List<Hospital> findAcceptingPatients() {
            return delegate.findAcceptingPatients();
        }
    }
}
