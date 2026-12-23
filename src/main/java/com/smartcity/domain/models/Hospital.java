package com.smartcity.domain.models;

import com.smartcity.common.utilities.DomainValidation;
import com.smartcity.domain.enums.CityArea;
import com.smartcity.domain.enums.HospitalStatus;

import java.util.Objects;

/**
 * A hospital and its current bed capacity.
 *
 * <p>Invariants: total beds are positive, available beds never exceed total
 * beds, and emergency capacity never exceeds total beds.</p>
 */
public record Hospital(
        String hospitalId,
        String name,
        CityArea area,
        int totalBeds,
        int availableBeds,
        int emergencyCapacity,
        String contactNumber,
        HospitalStatus status) {

    public Hospital {
        hospitalId = DomainValidation.requireIdentifier(hospitalId, "hospitalId");
        name = DomainValidation.requireText(name, "name");
        area = Objects.requireNonNull(area, "area");
        totalBeds = DomainValidation.requirePositive(totalBeds, "totalBeds");
        availableBeds = DomainValidation.requireNonNegative(availableBeds, "availableBeds");
        if (availableBeds > totalBeds) {
            throw new IllegalArgumentException(
                    "availableBeds must not exceed totalBeds (" + availableBeds + " > " + totalBeds + ")");
        }
        emergencyCapacity = DomainValidation.requireNonNegative(emergencyCapacity, "emergencyCapacity");
        if (emergencyCapacity > totalBeds) {
            throw new IllegalArgumentException(
                    "emergencyCapacity must not exceed totalBeds ("
                            + emergencyCapacity + " > " + totalBeds + ")");
        }
        contactNumber = DomainValidation.requireContactNumber(contactNumber, "contactNumber");
        status = Objects.requireNonNull(status, "status");
    }

    public int occupiedBeds() {
        return totalBeds - availableBeds;
    }

    public double occupancyRate() {
        return (double) occupiedBeds() / totalBeds;
    }

    public Hospital withAvailableBeds(int newAvailableBeds) {
        return new Hospital(
                hospitalId, name, area, totalBeds, newAvailableBeds,
                emergencyCapacity, contactNumber, status);
    }

    public Hospital withStatus(HospitalStatus newStatus) {
        return new Hospital(
                hospitalId, name, area, totalBeds, availableBeds,
                emergencyCapacity, contactNumber, newStatus);
    }
}
