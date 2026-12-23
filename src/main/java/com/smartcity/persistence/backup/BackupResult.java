package com.smartcity.persistence.backup;

import java.nio.file.Path;
import java.time.Instant;
import java.util.Objects;

/**
 * Result of creating a backup.
 */
public record BackupResult(
        Path location,
        int fileCount,
        long totalBytes,
        Instant createdAt,
        boolean compressed) {

    public BackupResult {
        location = Objects.requireNonNull(location, "location").toAbsolutePath().normalize();
        if (fileCount < 0) {
            throw new IllegalArgumentException("fileCount must not be negative");
        }
        if (totalBytes < 0) {
            throw new IllegalArgumentException("totalBytes must not be negative");
        }
        createdAt = Objects.requireNonNull(createdAt, "createdAt");
    }
}
