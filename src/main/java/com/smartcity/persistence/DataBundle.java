package com.smartcity.persistence;

import com.smartcity.common.utilities.DomainValidation;
import com.smartcity.domain.models.EmergencyCall;
import com.smartcity.domain.models.Hospital;
import com.smartcity.domain.models.Patient;
import com.smartcity.domain.models.Road;
import com.smartcity.domain.models.TrafficSignal;

import java.util.List;
import java.util.Objects;

/**
 * Portable JSON export of every repository-backed collection.
 */
public record DataBundle(
        String exportedAt,
        String applicationVersion,
        List<EmergencyCall> emergencies,
        List<Hospital> hospitals,
        List<Patient> patients,
        List<Road> roads,
        List<TrafficSignal> trafficSignals) {

    public DataBundle {
        exportedAt = DomainValidation.requireText(exportedAt, "exportedAt");
        applicationVersion = DomainValidation.requireText(applicationVersion, "applicationVersion");
        emergencies = List.copyOf(Objects.requireNonNull(emergencies, "emergencies"));
        hospitals = List.copyOf(Objects.requireNonNull(hospitals, "hospitals"));
        patients = List.copyOf(Objects.requireNonNull(patients, "patients"));
        roads = List.copyOf(Objects.requireNonNull(roads, "roads"));
        trafficSignals = List.copyOf(Objects.requireNonNull(trafficSignals, "trafficSignals"));
    }

    public int totalRecords() {
        return emergencies.size() + hospitals.size() + patients.size()
                + roads.size() + trafficSignals.size();
    }
}
