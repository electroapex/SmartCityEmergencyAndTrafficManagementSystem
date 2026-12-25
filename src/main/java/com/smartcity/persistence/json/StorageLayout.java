package com.smartcity.persistence.json;

import com.smartcity.config.ApplicationConfig;

import java.nio.file.Path;
import java.util.List;
import java.util.Objects;

/**
 * Canonical on-disk layout below the configured application data directory.
 *
 * <p>All paths are derived from {@link #root()}; no user-specific absolute path
 * is hardcoded.</p>
 */
public record StorageLayout(Path root) {

    public StorageLayout {
        root = Objects.requireNonNull(root, "root").toAbsolutePath().normalize();
    }

    public static StorageLayout from(ApplicationConfig config) {
        return new StorageLayout(Objects.requireNonNull(config, "config").dataDirectory());
    }

    public Path emergenciesDirectory() {
        return root.resolve("emergencies");
    }

    public Path emergencyCallsFile() {
        return emergenciesDirectory().resolve("emergency_calls.json");
    }

    public Path hospitalsDirectory() {
        return root.resolve("hospitals");
    }

    public Path hospitalsFile() {
        return hospitalsDirectory().resolve("hospitals.json");
    }

    public Path patientsFile() {
        return hospitalsDirectory().resolve("patients.json");
    }

    public Path roadsDirectory() {
        return root.resolve("roads");
    }

    public Path areasFile() {
        return roadsDirectory().resolve("areas.json");
    }

    public Path roadsFile() {
        return roadsDirectory().resolve("roads.json");
    }

    public Path roadHistoryFile() {
        return roadsDirectory().resolve("road_history.json");
    }

    public Path ambulancesDirectory() {
        return root.resolve("ambulances");
    }

    public Path ambulanceJourneysFile() {
        return ambulancesDirectory().resolve("ambulance_journeys.json");
    }

    public Path reroutingHistoryFile() {
        return ambulancesDirectory().resolve("rerouting_history.json");
    }

    public Path trafficDirectory() {
        return root.resolve("traffic");
    }

    public Path signalsFile() {
        return trafficDirectory().resolve("signals.json");
    }

    public Path trafficOptimizationsFile() {
        return trafficDirectory().resolve("optimizations.json");
    }

    public Path communicationDirectory() {
        return root.resolve("communication");
    }

    public Path messagesFile() {
        return communicationDirectory().resolve("messages.json");
    }

    public Path cacheDirectory() {
        return root.resolve("cache");
    }

    public Path cacheMetadataFile() {
        return cacheDirectory().resolve("cache_metadata.json");
    }

    public Path backupsDirectory() {
        return root.resolve("backups");
    }

    public List<Path> directories() {
        return List.of(
                root,
                emergenciesDirectory(),
                hospitalsDirectory(),
                roadsDirectory(),
                ambulancesDirectory(),
                trafficDirectory(),
                communicationDirectory(),
                cacheDirectory(),
                backupsDirectory());
    }
}
