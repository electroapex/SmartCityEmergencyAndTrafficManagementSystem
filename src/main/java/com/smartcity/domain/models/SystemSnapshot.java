package com.smartcity.domain.models;

import java.util.Objects;

/**
 * Immutable snapshot of the running application, JVM, operating system,
 * memory and configured storage locations.
 *
 * <p>The snapshot intentionally contains only JSON-friendly value types so it
 * can be rendered as a table or serialized directly.</p>
 */
public record SystemSnapshot(
        ApplicationInfo application,
        RuntimeInfo runtime,
        OperatingSystemInfo operatingSystem,
        MemoryInfo memory,
        StorageInfo storage,
        String capturedAt,
        long uptimeMillis) {

    public SystemSnapshot {
        Objects.requireNonNull(application, "application");
        Objects.requireNonNull(runtime, "runtime");
        Objects.requireNonNull(operatingSystem, "operatingSystem");
        Objects.requireNonNull(memory, "memory");
        Objects.requireNonNull(storage, "storage");
        Objects.requireNonNull(capturedAt, "capturedAt");
        if (uptimeMillis < 0) {
            throw new IllegalArgumentException("uptimeMillis must not be negative");
        }
    }

    public record ApplicationInfo(String name, String version, String colorMode, String logLevel) {
        public ApplicationInfo {
            Objects.requireNonNull(name, "name");
            Objects.requireNonNull(version, "version");
            Objects.requireNonNull(colorMode, "colorMode");
            Objects.requireNonNull(logLevel, "logLevel");
        }
    }

    public record RuntimeInfo(String javaVersion, String javaVendor, String jvmName, String jvmVersion) {
        public RuntimeInfo {
            Objects.requireNonNull(javaVersion, "javaVersion");
            Objects.requireNonNull(javaVendor, "javaVendor");
            Objects.requireNonNull(jvmName, "jvmName");
            Objects.requireNonNull(jvmVersion, "jvmVersion");
        }
    }

    public record OperatingSystemInfo(String name, String version, String arch, int availableProcessors) {
        public OperatingSystemInfo {
            Objects.requireNonNull(name, "name");
            Objects.requireNonNull(version, "version");
            Objects.requireNonNull(arch, "arch");
            if (availableProcessors < 1) {
                throw new IllegalArgumentException("availableProcessors must be positive");
            }
        }
    }

    public record MemoryInfo(long heapUsedBytes, long heapCommittedBytes, long heapMaxBytes, long nonHeapUsedBytes) {
        public MemoryInfo {
            if (heapUsedBytes < 0 || heapCommittedBytes < 0 || heapMaxBytes < 0 || nonHeapUsedBytes < 0) {
                throw new IllegalArgumentException("memory values must not be negative");
            }
        }
    }

    public record StorageInfo(
            String workingDirectory,
            String dataDirectory,
            String backupDirectory,
            String logDirectory,
            String configFile,
            boolean configFileLoaded) {

        public StorageInfo {
            Objects.requireNonNull(workingDirectory, "workingDirectory");
            Objects.requireNonNull(dataDirectory, "dataDirectory");
            Objects.requireNonNull(backupDirectory, "backupDirectory");
            Objects.requireNonNull(logDirectory, "logDirectory");
            Objects.requireNonNull(configFile, "configFile");
        }
    }
}
