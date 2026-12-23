package com.smartcity.domain.models;

import com.smartcity.common.utilities.DomainValidation;
import com.smartcity.domain.enums.PatientStatus;

import java.time.Instant;
import java.util.Objects;

/**
 * A patient treated in the hospital network.
 *
 * <p>Severity is an integer from {@value #MIN_SEVERITY_SCORE} (least severe)
 * to {@value #MAX_SEVERITY_SCORE} (most severe).</p>
 */
public record Patient(
        String patientId,
        String name,
        int severityScore,
        String assignedHospitalId,
        Instant admittedAt,
        PatientStatus status) {

    public static final int MIN_SEVERITY_SCORE = 1;
    public static final int MAX_SEVERITY_SCORE = 10;
    public static final int CRITICAL_SEVERITY_THRESHOLD = 8;

    public Patient {
        patientId = DomainValidation.requireIdentifier(patientId, "patientId");
        name = DomainValidation.requireText(name, "name");
        severityScore = DomainValidation.requireRange(
                severityScore, MIN_SEVERITY_SCORE, MAX_SEVERITY_SCORE, "severityScore");
        assignedHospitalId = DomainValidation.requireIdentifier(
                assignedHospitalId, "assignedHospitalId");
        admittedAt = DomainValidation.requireTimestamp(admittedAt, "admittedAt");
        status = Objects.requireNonNull(status, "status");
    }

    public boolean isCritical() {
        return severityScore >= CRITICAL_SEVERITY_THRESHOLD;
    }

    public Patient withStatus(PatientStatus newStatus) {
        return new Patient(patientId, name, severityScore, assignedHospitalId, admittedAt, newStatus);
    }

    public Patient withAssignedHospital(String newHospitalId) {
        return new Patient(patientId, name, severityScore, newHospitalId, admittedAt, status);
    }
}
