package com.smartcity.services;

import com.smartcity.common.utilities.SequentialIds;
import com.smartcity.domain.enums.PatientStatus;
import com.smartcity.domain.models.Patient;
import com.smartcity.persistence.repositories.PatientRepository;

import java.time.Instant;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

/**
 * Patient registration and lookup. Bed-changing admission operations live in
 * {@link HospitalAdmissionService}.
 */
public final class PatientService {

    private final PatientRepository repository;

    public PatientService(PatientRepository repository) {
        this.repository = Objects.requireNonNull(repository, "repository");
    }

    public Patient register(String name, int severityScore, String assignedHospitalId) {
        String id = SequentialIds.next(
                "P", repository.findAll().stream().map(Patient::patientId).toList(), 4);
        Patient patient = new Patient(
                id, name, severityScore, assignedHospitalId, Instant.now(), PatientStatus.REGISTERED);
        return repository.save(patient);
    }

    public List<Patient> findAll() {
        return repository.findAll();
    }

    public List<Patient> findActive() {
        return repository.findAll().stream().filter(patient -> patient.status().isActive()).toList();
    }

    public Optional<Patient> findById(String id) {
        return repository.findById(id);
    }
}
