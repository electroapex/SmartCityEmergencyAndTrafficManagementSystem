package com.smartcity.services;

import com.smartcity.domain.enums.RoadStatus;
import com.smartcity.domain.models.EmergencyCall;
import com.smartcity.domain.models.Hospital;
import com.smartcity.domain.models.Patient;
import com.smartcity.domain.models.Road;
import com.smartcity.domain.models.TrafficSignal;

import java.time.Instant;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;

/**
 * Aggregates the live counts shown on the interactive dashboard.
 */
public final class DashboardService {

    private static final DateTimeFormatter SHORT_TIME =
            DateTimeFormatter.ofPattern("MM-dd HH:mm").withZone(ZoneOffset.UTC);

    private final EmergencyService emergencies;
    private final HospitalService hospitals;
    private final PatientService patients;
    private final RoadService roads;
    private final TrafficSignalService signals;

    public DashboardService(
            EmergencyService emergencies,
            HospitalService hospitals,
            PatientService patients,
            RoadService roads,
            TrafficSignalService signals) {
        this.emergencies = Objects.requireNonNull(emergencies, "emergencies");
        this.hospitals = Objects.requireNonNull(hospitals, "hospitals");
        this.patients = Objects.requireNonNull(patients, "patients");
        this.roads = Objects.requireNonNull(roads, "roads");
        this.signals = Objects.requireNonNull(signals, "signals");
    }

    public DashboardSnapshot snapshot() {
        List<EmergencyCall> calls = emergencies.findAll();
        List<Hospital> hospitalList = hospitals.findAllHospitals();
        List<Patient> patientList = patients.findAll();
        List<Road> roadList = roads.findAll();
        List<TrafficSignal> signalList = signals.findAll();

        long activeEmergencies = calls.stream().filter(EmergencyCall::isActive).count();
        int totalBeds = hospitalList.stream().mapToInt(Hospital::totalBeds).sum();
        int availableBeds = hospitalList.stream().mapToInt(Hospital::availableBeds).sum();
        long roadClosures = roadList.stream()
                .filter(road -> road.status() == RoadStatus.CLOSED)
                .count();

        List<String> recentActivity = calls.stream()
                .sorted(Comparator.comparing(EmergencyCall::createdAt).reversed())
                .limit(5)
                .map(call -> call.callId() + "  " + call.priority().name()
                        + "  " + call.status() + "  " + SHORT_TIME.format(call.createdAt()))
                .toList();

        return new DashboardSnapshot(
                calls.size(),
                activeEmergencies,
                hospitalList.size(),
                availableBeds,
                totalBeds,
                patientList.size(),
                roadList.size(),
                roadClosures,
                signalList.size(),
                recentActivity.isEmpty() ? List.of("No recent activity") : recentActivity,
                Instant.now());
    }

    public record DashboardSnapshot(
            int emergencyCalls,
            long activeEmergencies,
            int hospitals,
            int availableBeds,
            int totalBeds,
            int patients,
            int roads,
            long roadClosures,
            int trafficSignals,
            List<String> recentActivity,
            Instant capturedAt) {

        public DashboardSnapshot {
            recentActivity = List.copyOf(recentActivity);
            Objects.requireNonNull(capturedAt, "capturedAt");
        }
    }
}
