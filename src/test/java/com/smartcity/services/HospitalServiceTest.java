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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class HospitalServiceTest {

    @TempDir
    Path tempDirectory;

    private HospitalRepository hospitalRepository;
    private PatientRepository patientRepository;
    private HospitalService service;

    @BeforeEach
    void setUp() {
        StorageLayout layout = new StorageLayout(tempDirectory.resolve("data"));
        JsonFileStore fileStore = new JsonFileStore(JsonMapperFactory.create());
        hospitalRepository = new JsonHospitalRepository(fileStore, layout);
        patientRepository = new JsonPatientRepository(fileStore, layout);
        service = new HospitalService(hospitalRepository, patientRepository);
    }

    @Test
    void registrationAndBedValidation() {
        Hospital hospital = service.registerHospital(
                "City General", CityArea.GULBERG, 10, 3, "042-1234567");

        assertEquals("H-001", hospital.hospitalId());
        assertEquals(10, hospital.availableBeds());
        assertEquals(3, hospital.emergencyCapacity());

        assertThrows(IllegalArgumentException.class, () -> service.registerHospital(
                "Zero Beds", CityArea.DHA, 0, 0, "042-1234567"));
        assertThrows(IllegalArgumentException.class, () -> service.registerHospital(
                "Bad Capacity", CityArea.DHA, 5, 6, "042-1234567"));
    }

    @Test
    void admitInsertsIntoAvlAndUpdatesBeds() {
        Hospital hospital = service.registerHospital(
                "City General", CityArea.GULBERG, 3, 1, "042-1234567");
        Patient registered = service.registerPatient("Sara", 7, hospital.hospitalId());
        assertEquals(PatientStatus.REGISTERED, registered.status());
        assertTrue(service.activePatientTree().isEmpty());

        Patient admitted = service.admit(hospital.hospitalId(), registered.patientId());

        assertEquals(PatientStatus.ADMITTED, admitted.status());
        assertEquals(2, service.findHospital("H-001").orElseThrow().availableBeds());
        assertEquals(1, service.activePatientTree().size());
        assertTrue(service.activePatientTree().isValidAvl());
        assertEquals(admitted, service.activePatientTree().search("P-0001").orElseThrow());
    }

    @Test
    void dischargeRemovesFromAvlAndFreesBed() {
        Hospital hospital = service.registerHospital(
                "City General", CityArea.GULBERG, 3, 1, "042-1234567");
        Patient patient = service.registerPatient("Sara", 7, hospital.hospitalId());
        service.admit(hospital.hospitalId(), patient.patientId());

        Patient discharged = service.discharge(patient.patientId());

        assertEquals(PatientStatus.DISCHARGED, discharged.status());
        assertEquals(3, service.findHospital("H-001").orElseThrow().availableBeds());
        assertEquals(0, service.activePatientTree().size());
        assertThrows(EntityNotFoundException.class, () -> service.discharge("P-9999"));
    }

    @Test
    void multipleAdmissionsKeepAvlBalanced() {
        Hospital hospital = service.registerHospital(
                "City General", CityArea.GULBERG, 20, 5, "042-1234567");
        for (int index = 1; index <= 12; index++) {
            Patient patient = service.registerPatient("Patient " + index, 5, hospital.hospitalId());
            service.admit(hospital.hospitalId(), patient.patientId());
        }

        assertEquals(12, service.activePatientTree().size());
        assertTrue(service.activePatientTree().isValidAvl());
        assertTrue(service.activePatientTree().height() <= 5);
        assertEquals(8, service.findHospital("H-001").orElseThrow().availableBeds());

        for (int index = 1; index <= 12; index += 2) {
            service.discharge(String.format("P-%04d", index));
            assertTrue(service.activePatientTree().isValidAvl());
        }
        assertEquals(6, service.activePatientTree().size());
        assertEquals(14, service.findHospital("H-001").orElseThrow().availableBeds());
    }

    @Test
    void fullHospitalRejectsAdmission() {
        Hospital hospital = service.registerHospital(
                "Tiny Clinic", CityArea.DHA, 1, 1, "042-1234567");
        Patient first = service.registerPatient("First", 5, hospital.hospitalId());
        Patient second = service.registerPatient("Second", 5, hospital.hospitalId());
        service.admit(hospital.hospitalId(), first.patientId());

        assertThrows(DomainRuleException.class,
                () -> service.admit(hospital.hospitalId(), second.patientId()));
        assertEquals(1, service.activePatientTree().size());
    }

    @Test
    void updateHospitalAndPatient() {
        Hospital hospital = service.registerHospital(
                "City General", CityArea.GULBERG, 10, 2, "042-1234567");
        Hospital updated = service.updateHospital(
                hospital.hospitalId(), "General Plus", CityArea.CANTT,
                3, "042-7654321", HospitalStatus.MAINTENANCE);

        assertEquals("General Plus", updated.name());
        assertEquals(CityArea.CANTT, updated.area());
        assertEquals(HospitalStatus.MAINTENANCE, updated.status());
        assertThrows(IllegalArgumentException.class, () -> service.updateHospital(
                hospital.hospitalId(), null, null, 11, null, null));

        Patient patient = service.registerPatient("Sara", 5, hospital.hospitalId());
        Patient edited = service.updatePatient(patient.patientId(), "Sara Ahmed", 9);
        assertEquals("Sara Ahmed", edited.name());
        assertEquals(9, edited.severityScore());
    }

    @Test
    void deleteHospitalGuardsAgainstAdmittedPatients() {
        Hospital hospital = service.registerHospital(
                "City General", CityArea.GULBERG, 5, 1, "042-1234567");
        Patient patient = service.registerPatient("Sara", 7, hospital.hospitalId());
        service.admit(hospital.hospitalId(), patient.patientId());

        assertThrows(DomainRuleException.class, () -> service.deleteHospital(hospital.hospitalId()));
        assertTrue(service.findHospital(hospital.hospitalId()).isPresent());

        service.discharge(patient.patientId());
        assertTrue(service.deleteHospital(hospital.hospitalId()));
        assertTrue(service.findHospital(hospital.hospitalId()).isEmpty());
    }

    @Test
    void searchAndOverview() {
        service.registerHospital("City General", CityArea.GULBERG, 10, 2, "042-1234567");
        Hospital full = service.registerHospital("Full Care", CityArea.DHA, 1, 0, "042-7654321");
        Patient patient = service.registerPatient("Sara", 7, "H-001");
        service.admit("H-001", patient.patientId());
        Patient other = service.registerPatient("Ali", 4, full.hospitalId());
        service.admit(full.hospitalId(), other.patientId());

        assertEquals(1, service.searchHospitals("general").size());
        assertEquals(1, service.searchPatients("ali").size());
        HospitalService.HospitalOverview overview = service.overview();
        assertEquals(2, overview.totalHospitals());
        assertEquals(2, overview.totalPatients());
        assertEquals(9, overview.availableBeds());
        assertEquals(2, overview.occupiedBeds());
        assertEquals(1, overview.fullHospitals());
        assertEquals(2, overview.recentlyAdmitted().size());
    }

    @Test
    void persistenceRecoveryRebuildsAvlFromActivePatients() {
        Hospital hospital = service.registerHospital(
                "City General", CityArea.GULBERG, 10, 2, "042-1234567");
        for (int index = 1; index <= 6; index++) {
            Patient patient = service.registerPatient("Patient " + index, 5, hospital.hospitalId());
            service.admit(hospital.hospitalId(), patient.patientId());
        }
        service.discharge("P-0002");
        service.discharge("P-0004");

        HospitalService restarted =
                new HospitalService(hospitalRepository, patientRepository);

        assertEquals(4, restarted.activePatientTree().size());
        assertTrue(restarted.activePatientTree().isValidAvl());
        assertTrue(restarted.activePatientTree().search("P-0001").isPresent());
        assertTrue(restarted.activePatientTree().search("P-0002").isEmpty());
        assertEquals(10 - 4, restarted.findHospital("H-001").orElseThrow().availableBeds());
    }

    @Test
    void transactionRollsBackWhenHospitalWriteFails() {
        Hospital hospital = service.registerHospital(
                "City General", CityArea.GULBERG, 10, 2, "042-1234567");
        Patient patient = service.registerPatient("Sara", 7, hospital.hospitalId());

        HospitalService broken = new HospitalService(
                new FailingHospitalRepository(hospitalRepository), patientRepository);
        broken.rebuildTree();

        assertThrows(DataAccessException.class,
                () -> broken.admit(hospital.hospitalId(), patient.patientId()));

        assertEquals(PatientStatus.REGISTERED,
                patientRepository.findById("P-0001").orElseThrow().status());
        assertEquals(10, hospitalRepository.findById("H-001").orElseThrow().availableBeds());
        assertTrue(broken.activePatientTree().isEmpty());
    }

    @Test
    void missingRecordsAreReported() {
        assertThrows(EntityNotFoundException.class,
                () -> service.admit("H-404", "P-0001"));
        service.registerHospital("City General", CityArea.GULBERG, 10, 2, "042-1234567");
        assertThrows(EntityNotFoundException.class,
                () -> service.admit("H-001", "P-404"));
    }

    /** Fails only on update so the patient write succeeds first. */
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
        public java.util.Optional<Hospital> findById(String id) {
            return delegate.findById(id);
        }

        @Override
        public java.util.List<Hospital> findAll() {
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
        public java.util.List<Hospital> findByArea(CityArea area) {
            return delegate.findByArea(area);
        }

        @Override
        public java.util.List<Hospital> findAcceptingPatients() {
            return delegate.findAcceptingPatients();
        }
    }
}
