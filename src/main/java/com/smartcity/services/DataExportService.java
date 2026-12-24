package com.smartcity.services;

import com.smartcity.common.exceptions.DataAccessException;
import com.smartcity.common.utilities.AppVersion;
import com.smartcity.persistence.DataBundle;
import com.smartcity.persistence.ExportResult;
import com.smartcity.persistence.json.JsonFileStore;
import com.smartcity.persistence.repositories.AmbulanceJourneyRepository;
import com.smartcity.persistence.repositories.EmergencyRepository;
import com.smartcity.persistence.repositories.HospitalRepository;
import com.smartcity.persistence.repositories.HuffmanMessageRepository;
import com.smartcity.persistence.repositories.PatientRepository;
import com.smartcity.persistence.repositories.ReroutingHistoryRepository;
import com.smartcity.persistence.repositories.RoadRepository;
import com.smartcity.persistence.repositories.TrafficSignalRepository;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.Objects;

/**
 * Exports all repository-backed collections into one portable JSON document.
 */
public final class DataExportService {

    private final JsonFileStore fileStore;
    private final EmergencyRepository emergencyRepository;
    private final HospitalRepository hospitalRepository;
    private final PatientRepository patientRepository;
    private final RoadRepository roadRepository;
    private final TrafficSignalRepository trafficSignalRepository;
    private final AmbulanceJourneyRepository ambulanceJourneyRepository;
    private final ReroutingHistoryRepository reroutingHistoryRepository;
    private final HuffmanMessageRepository huffmanMessageRepository;

    public DataExportService(
            JsonFileStore fileStore,
            EmergencyRepository emergencyRepository,
            HospitalRepository hospitalRepository,
            PatientRepository patientRepository,
            RoadRepository roadRepository,
            TrafficSignalRepository trafficSignalRepository,
            AmbulanceJourneyRepository ambulanceJourneyRepository,
            ReroutingHistoryRepository reroutingHistoryRepository,
            HuffmanMessageRepository huffmanMessageRepository) {
        this.fileStore = Objects.requireNonNull(fileStore, "fileStore");
        this.emergencyRepository = Objects.requireNonNull(emergencyRepository, "emergencyRepository");
        this.hospitalRepository = Objects.requireNonNull(hospitalRepository, "hospitalRepository");
        this.patientRepository = Objects.requireNonNull(patientRepository, "patientRepository");
        this.roadRepository = Objects.requireNonNull(roadRepository, "roadRepository");
        this.trafficSignalRepository = Objects.requireNonNull(trafficSignalRepository, "trafficSignalRepository");
        this.ambulanceJourneyRepository = Objects.requireNonNull(
                ambulanceJourneyRepository, "ambulanceJourneyRepository");
        this.reroutingHistoryRepository = Objects.requireNonNull(
                reroutingHistoryRepository, "reroutingHistoryRepository");
        this.huffmanMessageRepository = Objects.requireNonNull(
                huffmanMessageRepository, "huffmanMessageRepository");
    }

    public ExportResult export(Path outputFile, boolean overwrite) {
        Objects.requireNonNull(outputFile, "outputFile");
        Path target = outputFile.toAbsolutePath().normalize();

        if (Files.isDirectory(target)) {
            throw new DataAccessException("Export destination is a directory: " + target);
        }
        if (Files.exists(target) && !overwrite) {
            throw new DataAccessException(
                    "Export destination already exists: " + target + " (use --overwrite)");
        }

        DataBundle bundle = new DataBundle(
                Instant.now().toString(),
                AppVersion.version(),
                emergencyRepository.findAll(),
                hospitalRepository.findAll(),
                patientRepository.findAll(),
                roadRepository.findAll(),
                trafficSignalRepository.findAll(),
                ambulanceJourneyRepository.findAll(),
                reroutingHistoryRepository.findAll(),
                huffmanMessageRepository.findAll());

        fileStore.write(target, bundle);
        return new ExportResult(
                target,
                bundle.emergencies().size(),
                bundle.hospitals().size(),
                bundle.patients().size(),
                bundle.roads().size(),
                bundle.trafficSignals().size(),
                bundle.ambulanceJourneys().size(),
                bundle.reroutingHistory().size(),
                bundle.huffmanMessages().size());
    }
}
