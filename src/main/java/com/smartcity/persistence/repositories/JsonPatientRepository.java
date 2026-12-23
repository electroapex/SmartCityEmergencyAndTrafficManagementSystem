package com.smartcity.persistence.repositories;

import com.smartcity.domain.enums.PatientStatus;
import com.smartcity.domain.models.Patient;
import com.smartcity.persistence.json.JsonFileStore;
import com.smartcity.persistence.json.StorageLayout;

import java.util.List;
import java.util.Objects;

public final class JsonPatientRepository
        extends AbstractJsonRepository<Patient>
        implements PatientRepository {

    public JsonPatientRepository(JsonFileStore fileStore, StorageLayout layout) {
        super(new JsonCollectionStore<>(
                fileStore,
                layout.patientsFile(),
                Patient.class,
                Patient::patientId));
    }

    @Override
    public List<Patient> findByHospitalId(String hospitalId) {
        return findAllMatching(patient ->
                Objects.requireNonNull(hospitalId, "hospitalId").equals(patient.assignedHospitalId()));
    }

    @Override
    public List<Patient> findByStatus(PatientStatus status) {
        Objects.requireNonNull(status, "status");
        return findAllMatching(patient -> patient.status() == status);
    }
}
