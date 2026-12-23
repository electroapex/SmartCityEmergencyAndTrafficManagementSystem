package com.smartcity.domain.enums;

/**
 * Operational state of a hospital.
 */
public enum HospitalStatus {
    OPERATIONAL,
    MAINTENANCE,
    CLOSED;

    public boolean acceptsPatients() {
        return this == OPERATIONAL;
    }
}
