package com.smartcity.domain.models;

import com.smartcity.domain.enums.PatientStatus;
import org.junit.jupiter.api.Test;

import java.time.Instant;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PatientTest {

    private static final Instant ADMITTED_AT = Instant.parse("2026-12-23T11:30:00Z");

    private static Patient patient(int severity) {
        return new Patient(
                "P-001", "Sara Ahmed", severity, "H-001", ADMITTED_AT, PatientStatus.ADMITTED);
    }

    @Test
    void acceptsSeverityBoundaries() {
        assertEquals(1, patient(1).severityScore());
        assertEquals(10, patient(10).severityScore());
    }

    @Test
    void rejectsSeverityOutsideRange() {
        assertThrows(IllegalArgumentException.class, () -> patient(0));
        assertThrows(IllegalArgumentException.class, () -> patient(11));
    }

    @Test
    void rejectsMissingFields() {
        assertThrows(IllegalArgumentException.class, () -> new Patient(
                " ", "Sara", 5, "H-001", ADMITTED_AT, PatientStatus.ADMITTED));
        assertThrows(IllegalArgumentException.class, () -> new Patient(
                "P-001", " ", 5, "H-001", ADMITTED_AT, PatientStatus.ADMITTED));
        assertThrows(IllegalArgumentException.class, () -> new Patient(
                "P-001", "Sara", 5, " ", ADMITTED_AT, PatientStatus.ADMITTED));
        assertThrows(NullPointerException.class, () -> new Patient(
                "P-001", "Sara", 5, "H-001", null, PatientStatus.ADMITTED));
        assertThrows(NullPointerException.class, () -> new Patient(
                "P-001", "Sara", 5, "H-001", ADMITTED_AT, null));
    }

    @Test
    void flagsCriticalSeverity() {
        assertFalse(patient(7).isCritical());
        assertTrue(patient(8).isCritical());
        assertTrue(patient(10).isCritical());
    }

    @Test
    void patientStatusDistinguishesRegistrationFromAdmission() {
        Patient registered = new Patient(
                "P-001", "Sara", 5, "H-001", ADMITTED_AT, PatientStatus.REGISTERED);

        assertFalse(registered.status().isActive());
        assertTrue(PatientStatus.ADMITTED.isActive());
        assertTrue(PatientStatus.UNDER_TREATMENT.isActive());
        assertFalse(PatientStatus.DISCHARGED.isActive());
        assertFalse(PatientStatus.TRANSFERRED.isActive());
    }

    @Test
    void withersCreateUpdatedCopies() {
        Patient original = patient(5);

        Patient discharged = original.withStatus(PatientStatus.DISCHARGED);
        Patient transferred = original.withAssignedHospital("H-002");

        assertEquals(PatientStatus.ADMITTED, original.status());
        assertEquals(PatientStatus.DISCHARGED, discharged.status());
        assertEquals("H-002", transferred.assignedHospitalId());
        assertEquals("H-001", original.assignedHospitalId());
    }

    @Test
    void equalityIncludesAllFields() {
        assertEquals(patient(5), patient(5));
        assertEquals(patient(5).hashCode(), patient(5).hashCode());
        assertNotEquals(patient(5), patient(6));
    }
}
