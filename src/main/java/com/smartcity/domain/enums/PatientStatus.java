package com.smartcity.domain.enums;

/**
 * Lifecycle state of a patient.
 */
public enum PatientStatus {
    REGISTERED,
    ADMITTED,
    UNDER_TREATMENT,
    DISCHARGED,
    TRANSFERRED;

    public boolean isActive() {
        return this == ADMITTED || this == UNDER_TREATMENT;
    }
}
