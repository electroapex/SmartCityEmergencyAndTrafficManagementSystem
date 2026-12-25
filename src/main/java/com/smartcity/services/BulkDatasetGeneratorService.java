package com.smartcity.services;

import com.smartcity.common.utilities.SequentialIds;
import com.smartcity.domain.enums.CityArea;
import com.smartcity.domain.enums.EmergencyPriority;
import com.smartcity.domain.enums.EmergencyStatus;
import com.smartcity.domain.enums.HospitalStatus;
import com.smartcity.domain.enums.PatientStatus;
import com.smartcity.domain.enums.TrafficPhase;
import com.smartcity.domain.models.EmergencyCall;
import com.smartcity.domain.models.Hospital;
import com.smartcity.domain.models.Patient;
import com.smartcity.domain.models.TrafficSignal;
import com.smartcity.domain.models.TrafficTiming;
import com.smartcity.persistence.repositories.EmergencyRepository;
import com.smartcity.persistence.repositories.HospitalRepository;
import com.smartcity.persistence.repositories.PatientRepository;
import com.smartcity.persistence.repositories.TrafficSignalRepository;

import java.time.Instant;
import java.util.List;
import java.util.Objects;
import java.util.Random;

/**
 * Generates deterministic, realistic bulk datasets for every SmartCity module
 * and persists them through the existing JSON repositories.
 */
public final class BulkDatasetGeneratorService {

    public record BulkGenerationSummary(
            int emergenciesCreated,
            int hospitalsCreated,
            int patientsCreated,
            int trafficSignalsCreated,
            int huffmanMessagesCreated) {
    }

    private static final String[] DESCRIPTIONS = {
            "Multi-vehicle collision reported",
            "Cardiac arrest emergency",
            "Structure fire alarm",
            "Power line down blocking road",
            "Medical distress call",
            "Traffic signal outage causing gridlock"
    };

    private static final String[] FIRST_NAMES = {
            "Ali", "Ahmed", "Sara", "Ayesha", "Usman", "Zainab", "Bilal", "Fatima", "Omar", "Hina"
    };

    private static final String[] LAST_NAMES = {
            "Khan", "Malik", "Raza", "Hussain", "Sheikh", "Butt", "Chaudhry", "Qureshi", "Siddiqui", "Mirza"
    };

    private final EmergencyRepository emergencyRepository;
    private final HospitalRepository hospitalRepository;
    private final PatientRepository patientRepository;
    private final TrafficSignalRepository trafficSignalRepository;
    private final HuffmanService huffmanService;

    public BulkDatasetGeneratorService(
            EmergencyRepository emergencyRepository,
            HospitalRepository hospitalRepository,
            PatientRepository patientRepository,
            TrafficSignalRepository trafficSignalRepository,
            HuffmanService huffmanService) {
        this.emergencyRepository = Objects.requireNonNull(emergencyRepository, "emergencyRepository");
        this.hospitalRepository = Objects.requireNonNull(hospitalRepository, "hospitalRepository");
        this.patientRepository = Objects.requireNonNull(patientRepository, "patientRepository");
        this.trafficSignalRepository = Objects.requireNonNull(trafficSignalRepository, "trafficSignalRepository");
        this.huffmanService = Objects.requireNonNull(huffmanService, "huffmanService");
    }

    public BulkGenerationSummary generateAll(int countPerSection, long seed) {
        if (countPerSection <= 0) {
            throw new IllegalArgumentException("countPerSection must be positive");
        }
        Random random = new Random(seed);
        int hospitals = generateHospitals(countPerSection, random);
        int patients = generatePatients(countPerSection, random);
        int emergencies = generateEmergencies(countPerSection, random);
        int signals = generateTrafficSignals(countPerSection, random);
        int messages = generateHuffmanMessages(countPerSection, random);
        return new BulkGenerationSummary(emergencies, hospitals, patients, signals, messages);
    }

    public int generateEmergencies(int count, Random random) {
        CityArea[] areas = CityArea.values();
        EmergencyPriority[] priorities = EmergencyPriority.values();
        long baseSeq = emergencyRepository.findAll().stream()
                .mapToLong(EmergencyCall::arrivalSequence).max().orElse(0L);
        List<String> ids = new java.util.ArrayList<>(emergencyRepository.findAll().stream()
                .map(EmergencyCall::callId).toList());
        Instant baseTime = Instant.parse("2026-12-01T00:00:00Z");

        for (int i = 0; i < count; i++) {
            String id = SequentialIds.next("EM", ids, 4);
            ids.add(id);
            String caller = FIRST_NAMES[random.nextInt(FIRST_NAMES.length)] + " "
                    + LAST_NAMES[random.nextInt(LAST_NAMES.length)];
            String phone = String.format("0300-%07d", 1000000 + random.nextInt(8999999));
            String desc = DESCRIPTIONS[random.nextInt(DESCRIPTIONS.length)];
            String loc = areas[i % areas.length].displayName() + " Sector " + (1 + (i % 12));
            EmergencyPriority priority = priorities[random.nextInt(priorities.length)];
            EmergencyStatus status = (i % 5 == 0) ? EmergencyStatus.DISPATCHED : EmergencyStatus.PENDING;
            emergencyRepository.save(new EmergencyCall(
                    id, caller, phone, desc, loc, priority,
                    baseTime.plusSeconds(i * 30L), baseSeq + i + 1, status));
        }
        return count;
    }

    public int generateHospitals(int count, Random random) {
        CityArea[] areas = CityArea.values();
        List<String> ids = new java.util.ArrayList<>(hospitalRepository.findAll().stream()
                .map(Hospital::hospitalId).toList());

        for (int i = 0; i < count; i++) {
            String id = SequentialIds.next("H", ids, 4);
            ids.add(id);
            CityArea area = areas[i % areas.length];
            int totalBeds = 50 + random.nextInt(200);
            int emergencyCap = Math.max(10, Math.min(totalBeds, totalBeds / 4));
            int availableBeds = random.nextInt(totalBeds + 1);
            String phone = String.format("042-%07d", 3000000 + random.nextInt(6999999));
            hospitalRepository.save(new Hospital(
                    id,
                    area.displayName() + " Medical Center " + (i + 1),
                    area,
                    totalBeds,
                    availableBeds,
                    emergencyCap,
                    phone,
                    HospitalStatus.OPERATIONAL));
        }
        return count;
    }

    public int generatePatients(int count, Random random) {
        List<Hospital> hospitals = hospitalRepository.findAll();
        if (hospitals.isEmpty()) {
            throw new IllegalStateException("Cannot generate patients without registered hospitals");
        }
        List<String> ids = new java.util.ArrayList<>(patientRepository.findAll().stream()
                .map(Patient::patientId).toList());
        Instant baseTime = Instant.parse("2026-12-01T00:00:00Z");

        for (int i = 0; i < count; i++) {
            String id = SequentialIds.next("P", ids, 4);
            ids.add(id);
            String name = FIRST_NAMES[random.nextInt(FIRST_NAMES.length)] + " "
                    + LAST_NAMES[random.nextInt(LAST_NAMES.length)];
            int severity = 1 + random.nextInt(10);
            Hospital hospital = hospitals.get(i % hospitals.size());
            patientRepository.save(new Patient(
                    id, name, severity, hospital.hospitalId(),
                    baseTime.plusSeconds(i * 45L), PatientStatus.REGISTERED));
        }
        return count;
    }

    public int generateTrafficSignals(int count, Random random) {
        CityArea[] areas = CityArea.values();
        TrafficPhase[] phases = TrafficPhase.values();
        List<String> ids = new java.util.ArrayList<>(trafficSignalRepository.findAll().stream()
                .map(TrafficSignal::signalId).toList());

        for (int i = 0; i < count; i++) {
            String id = SequentialIds.next("S", ids, 4);
            ids.add(id);
            int minG = 5 + random.nextInt(6);
            int maxG = minG + 15 + random.nextInt(25);
            int curG = minG + random.nextInt(maxG - minG + 1);
            int cycle = Math.max(90, maxG + 30);
            int vehicles = random.nextInt(150);
            trafficSignalRepository.save(new TrafficSignal(
                    id,
                    areas[i % areas.length].displayName() + " Junction " + (i + 1),
                    phases[i % phases.length],
                    vehicles,
                    vehicles * (5L + random.nextInt(10)),
                    new TrafficTiming(minG, maxG, curG, cycle)));
        }
        return count;
    }

    public int generateHuffmanMessages(int count, Random random) {
        CityArea[] areas = CityArea.values();
        for (int i = 0; i < count; i++) {
            String text = String.format("Dispatch #%d: %s at %s (%d units)",
                    i + 1,
                    DESCRIPTIONS[random.nextInt(DESCRIPTIONS.length)],
                    areas[i % areas.length].displayName(),
                    1 + random.nextInt(4));
            huffmanService.encode(text);
        }
        return count;
    }
}
