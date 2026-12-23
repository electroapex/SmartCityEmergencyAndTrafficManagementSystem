package com.smartcity.persistence.repositories;

import com.smartcity.domain.enums.PatientStatus;
import com.smartcity.domain.models.Patient;

import java.util.List;

/**
 * Persistence contract for patients.
 */
public interface PatientRepository extends Repository<Patient, String> {

    List<Patient> findByHospitalId(String hospitalId);

    List<Patient> findByStatus(PatientStatus status);
}
