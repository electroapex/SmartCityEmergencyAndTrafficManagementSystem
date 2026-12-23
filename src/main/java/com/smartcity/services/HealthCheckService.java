package com.smartcity.services;

import com.smartcity.common.utilities.HumanReadable;
import com.smartcity.config.ApplicationConfig;
import com.smartcity.domain.enums.HealthStatus;
import com.smartcity.domain.interfaces.HealthCheck;
import com.smartcity.domain.models.HealthCheckResult;
import com.smartcity.domain.models.HealthReport;

import java.io.IOException;
import java.nio.file.FileStore;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.List;
import java.util.Objects;

/**
 * Runs the application's health probes: Java runtime, writable storage
 * locations, configuration readability, and free disk space.
 */
public final class HealthCheckService {

    private static final long BYTES_PER_MEGABYTE = 1024L * 1024L;
    private static final int MINIMUM_JAVA_FEATURE = 21;
    private static final int DEFAULT_MINIMUM_FREE_SPACE_MB = 100;

    private final ApplicationConfig config;

    public HealthCheckService(ApplicationConfig config) {
        this.config = Objects.requireNonNull(config, "config");
    }

    public HealthReport check() {
        return check(DEFAULT_MINIMUM_FREE_SPACE_MB);
    }

    public HealthReport check(int minimumFreeSpaceMb) {
        if (minimumFreeSpaceMb <= 0) {
            throw new IllegalArgumentException("minimumFreeSpaceMb must be positive");
        }
        List<HealthCheck> checks = List.of(
                this::checkJavaRuntime,
                () -> checkDirectory("Data directory", config.dataDirectory()),
                () -> checkDirectory("Backup directory", config.backupDirectory()),
                () -> checkDirectory("Log directory", config.logDirectory()),
                this::checkConfigurationFile,
                () -> checkDiskSpace(minimumFreeSpaceMb));

        List<HealthCheckResult> results = checks.stream().map(HealthCheck::check).toList();
        return new HealthReport(Instant.now().toString(), results);
    }

    private HealthCheckResult checkJavaRuntime() {
        Runtime.Version version = Runtime.version();
        if (version.feature() < MINIMUM_JAVA_FEATURE) {
            return new HealthCheckResult(
                    "Java runtime",
                    HealthStatus.DOWN,
                    "Java " + version.feature() + " detected; Java " + MINIMUM_JAVA_FEATURE + "+ is required.");
        }
        return new HealthCheckResult(
                "Java runtime",
                HealthStatus.UP,
                "Java " + version + " (" + System.getProperty("java.vendor", "unknown vendor") + ")");
    }

    private HealthCheckResult checkDirectory(String name, Path directory) {
        if (Files.exists(directory)) {
            if (Files.isDirectory(directory) && Files.isWritable(directory)) {
                return new HealthCheckResult(name, HealthStatus.UP, directory + " (writable)");
            }
            return new HealthCheckResult(name, HealthStatus.DOWN, directory + " (not a writable directory)");
        }
        Path parent = nearestExistingParent(directory);
        if (parent != null && Files.isWritable(parent)) {
            return new HealthCheckResult(
                    name,
                    HealthStatus.UP,
                    directory + " (not created yet; " + parent + " is writable)");
        }
        return new HealthCheckResult(
                name,
                HealthStatus.DOWN,
                directory + " (missing and no writable parent directory)");
    }

    private HealthCheckResult checkConfigurationFile() {
        Path file = config.configFile();
        if (!Files.exists(file)) {
            return new HealthCheckResult(
                    "Configuration",
                    HealthStatus.UP,
                    file + " (not present; built-in defaults in use)");
        }
        if (Files.isRegularFile(file) && Files.isReadable(file)) {
            return new HealthCheckResult(
                    "Configuration",
                    HealthStatus.UP,
                    file + (config.configFileLoaded() ? " (loaded)" : " (readable)"));
        }
        return new HealthCheckResult("Configuration", HealthStatus.DOWN, file + " (not readable)");
    }

    private HealthCheckResult checkDiskSpace(int minimumFreeSpaceMb) {
        Path dataDirectory = config.dataDirectory();
        Path probe = Files.exists(dataDirectory) ? dataDirectory : nearestExistingParent(dataDirectory);
        if (probe == null) {
            return new HealthCheckResult(
                    "Disk space",
                    HealthStatus.DOWN,
                    "No existing parent directory for " + dataDirectory);
        }
        try {
            FileStore store = Files.getFileStore(probe);
            long usable = store.getUsableSpace();
            long required = minimumFreeSpaceMb * BYTES_PER_MEGABYTE;
            if (usable >= required) {
                return new HealthCheckResult(
                        "Disk space",
                        HealthStatus.UP,
                        HumanReadable.bytes(usable) + " free (minimum " + minimumFreeSpaceMb + " MB)");
            }
            return new HealthCheckResult(
                    "Disk space",
                    HealthStatus.DEGRADED,
                    HumanReadable.bytes(usable) + " free (below minimum " + minimumFreeSpaceMb + " MB)");
        } catch (IOException exception) {
            return new HealthCheckResult(
                    "Disk space",
                    HealthStatus.DOWN,
                    "Unable to inspect the data volume: " + exception.getMessage());
        }
    }

    private static Path nearestExistingParent(Path path) {
        Path candidate = path.getParent();
        while (candidate != null && !Files.exists(candidate)) {
            candidate = candidate.getParent();
        }
        return candidate;
    }
}
