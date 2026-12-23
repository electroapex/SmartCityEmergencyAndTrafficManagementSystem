package com.smartcity.services;

import com.smartcity.common.exceptions.DomainRuleException;
import com.smartcity.common.exceptions.EntityNotFoundException;
import com.smartcity.domain.enums.PatientStatus;
import com.smartcity.domain.models.Hospital;
import com.smartcity.domain.models.Patient;
import com.smartcity.persistence.RepositoryTransaction;
import com.smartcity.persistence.repositories.HospitalRepository;
import com.smartcity.persistence.repositories.PatientRepository;

import java.time.Instant;
import java.util.Objects;

/**
 * Coordinates hospital bed availability with patient state.
 *
 * <p>Each operation validates both aggregates first, then applies the related
 * writes in a {@link RepositoryTransaction}. If any write fails, the applied
 * writes are rolled back so the two JSON files do not diverge.</p>
 */
public final class HospitalAdmissionService {

    private final HospitalRepository hospitalRepository;
    private final PatientRepository patientRepository;

    public HospitalAdmissionService(
            HospitalRepository hospitalRepository,
            PatientRepository patientRepository) {
        this.hospitalRepository = Objects.requireNonNull(hospitalRepository, "hospitalRepository");
        this.patientRepository = Objects.requireNonNull(patientRepository, "patientRepository");
    }

    public Patient admit(String hospitalId, String patientId) {
        Hospital hospital = requireHospital(hospitalId);
        Patient patient = requirePatient(patientId);

        if (!hospital.status().acceptsPatients()) {
            throw new DomainRuleException("Hospital '" + hospitalId + "' is not accepting patients.");
        }
        if (hospital.availableBeds() <= 0) {
            throw new DomainRuleException("Hospital '" + hospitalId + "' has no available beds.");
        }
        if (patient.status().isActive()) {
            throw new DomainRuleException(
                    "Patient '" + patientId + "' is already active at hospital '"
                            + patient.assignedHospitalId() + "'.");
        }

        Patient admitted = new Patient(
                patient.patientId(),
                patient.name(),
                patient.severityScore(),
                hospital.hospitalId(),
                Instant.now(),
                PatientStatus.ADMITTED);
        Hospital withBedUsed = hospital.withAvailableBeds(hospital.availableBeds() - 1);

        RepositoryTransaction transaction = new RepositoryTransaction();
        transaction.add(
                () -> patientRepository.update(admitted),
                () -> patientRepository.update(patient));
        transaction.add(
                () -> hospitalRepository.update(withBedUsed),
                () -> hospitalRepository.update(hospital));
        transaction.commit();
        return admitted;
    }

    public Patient discharge(String hospitalId, String patientId) {
        Hospital hospital = requireHospital(hospitalId);
        Patient patient = requirePatient(patientId);

        if (!patient.status().isActive()) {
            throw new DomainRuleException("Patient '" + patientId + "' is not currently admitted.");
        }
        if (!hospital.hospitalId().equals(patient.assignedHospitalId())) {
            throw new DomainRuleException(
                    "Patient '" + patientId + "' is assigned to hospital '"
                            + patient.assignedHospitalId() + "', not '" + hospitalId + "'.");
        }

        Patient discharged = new Patient(
                patient.patientId(),
                patient.name(),
                patient.severityScore(),
                patient.assignedHospitalId(),
                patient.admittedAt(),
                PatientStatus.DISCHARGED);
        Hospital withBedFreed = hospital.withAvailableBeds(hospital.availableBeds() + 1);

        RepositoryTransaction transaction = new RepositoryTransaction();
        transaction.add(
                () -> patientRepository.update(discharged),
                () -> patientRepository.update(patient));
        transaction.add(
                () -> hospitalRepository.update(withBedFreed),
                () -> hospitalRepository.update(hospital));
        transaction.commit();
        return discharged;
    }

    public Patient transfer(String fromHospitalId, String toHospitalId, String patientId) {
        if (fromHospitalId.equalsIgnoreCase(toHospitalId)) {
            throw new DomainRuleException("Source and destination hospitals must be different.");
        }
        Hospital source = requireHospital(fromHospitalId);
        Hospital destination = requireHospital(toHospitalId);
        Patient patient = requirePatient(patientId);

        if (!patient.status().isActive()) {
            throw new DomainRuleException("Patient '" + patientId + "' is not currently admitted.");
        }
        if (!source.hospitalId().equals(patient.assignedHospitalId())) {
            throw new DomainRuleException(
                    "Patient '" + patientId + "' is not assigned to hospital '" + fromHospitalId + "'.");
        }
        if (!destination.status().acceptsPatients()) {
            throw new DomainRuleException("Hospital '" + toHospitalId + "' is not accepting patients.");
        }
        if (destination.availableBeds() <= 0) {
            throw new DomainRuleException("Hospital '" + toHospitalId + "' has no available beds.");
        }

        Patient transferred = new Patient(
                patient.patientId(),
                patient.name(),
                patient.severityScore(),
                destination.hospitalId(),
                patient.admittedAt(),
                PatientStatus.ADMITTED);
        Hospital sourceWithBedFreed = source.withAvailableBeds(source.availableBeds() + 1);
        Hospital destinationWithBedUsed = destination.withAvailableBeds(destination.availableBeds() - 1);

        RepositoryTransaction transaction = new RepositoryTransaction();
        transaction.add(
                () -> patientRepository.update(transferred),
                () -> patientRepository.update(patient));
        transaction.add(
                () -> hospitalRepository.update(sourceWithBedFreed),
                () -> hospitalRepository.update(source));
        transaction.add(
                () -> hospitalRepository.update(destinationWithBedUsed),
                () -> hospitalRepository.update(destination));
        transaction.commit();
        return transferred;
    }

    private Hospital requireHospital(String hospitalId) {
        return hospitalRepository.findById(hospitalId)
                .orElseThrow(() -> new EntityNotFoundException(
                        "Hospital '" + hospitalId + "' was not found."));
    }

    private Patient requirePatient(String patientId) {
        return patientRepository.findById(patientId)
                .orElseThrow(() -> new EntityNotFoundException(
                        "Patient '" + patientId + "' was not found."));
    }
}
