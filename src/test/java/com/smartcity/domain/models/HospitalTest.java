package com.smartcity.domain.models;

import com.smartcity.domain.enums.CityArea;
import com.smartcity.domain.enums.HospitalStatus;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class HospitalTest {

    private static Hospital hospital() {
        return new Hospital(
                "H-001", "City General", CityArea.GULBERG,
                100, 25, 20, "042-1234567", HospitalStatus.OPERATIONAL);
    }

    @Test
    void computesOccupancy() {
        Hospital hospital = hospital();

        assertEquals(75, hospital.occupiedBeds());
        assertEquals(0.75, hospital.occupancyRate(), 1.0e-9);
    }

    @Test
    void validatesBedConstraints() {
        assertThrows(IllegalArgumentException.class, () -> new Hospital(
                "H-001", "City General", CityArea.GULBERG,
                0, 0, 0, "042-1234567", HospitalStatus.OPERATIONAL));
        assertThrows(IllegalArgumentException.class, () -> new Hospital(
                "H-001", "City General", CityArea.GULBERG,
                100, -1, 20, "042-1234567", HospitalStatus.OPERATIONAL));
        assertThrows(IllegalArgumentException.class, () -> new Hospital(
                "H-001", "City General", CityArea.GULBERG,
                100, 101, 20, "042-1234567", HospitalStatus.OPERATIONAL));
        assertThrows(IllegalArgumentException.class, () -> new Hospital(
                "H-001", "City General", CityArea.GULBERG,
                100, 25, -1, "042-1234567", HospitalStatus.OPERATIONAL));
        assertThrows(IllegalArgumentException.class, () -> new Hospital(
                "H-001", "City General", CityArea.GULBERG,
                100, 25, 101, "042-1234567", HospitalStatus.OPERATIONAL));
    }

    @Test
    void hospitalStatusControlsPatientAcceptance() {
        assertTrue(HospitalStatus.OPERATIONAL.acceptsPatients());
        assertFalse(HospitalStatus.MAINTENANCE.acceptsPatients());
        assertFalse(HospitalStatus.CLOSED.acceptsPatients());
    }

    @Test
    void withersCreateUpdatedCopies() {
        Hospital original = hospital();

        Hospital updatedBeds = original.withAvailableBeds(10);
        Hospital updatedStatus = original.withStatus(HospitalStatus.MAINTENANCE);

        assertEquals(25, original.availableBeds());
        assertEquals(10, updatedBeds.availableBeds());
        assertEquals(HospitalStatus.MAINTENANCE, updatedStatus.status());
        assertEquals(HospitalStatus.OPERATIONAL, original.status());
    }

    @Test
    void equalityIncludesAllFields() {
        assertEquals(hospital(), hospital());
        assertEquals(hospital().hashCode(), hospital().hashCode());
        assertNotEquals(hospital(), hospital().withAvailableBeds(10));
    }
}
