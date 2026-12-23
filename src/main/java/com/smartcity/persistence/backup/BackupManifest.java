package com.smartcity.persistence.backup;

import com.smartcity.common.utilities.DomainValidation;

import java.time.Instant;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;

/**
 * Metadata stored as {@code manifest.json} in every backup.
 */
public record BackupManifest(
        int formatVersion,
        Instant createdAt,
        String applicationVersion,
        List<BackupFileEntry> files) {

    public static final int CURRENT_FORMAT_VERSION = 1;

    public BackupManifest {
        if (formatVersion <= 0) {
            throw new IllegalArgumentException("formatVersion must be positive");
        }
        createdAt = DomainValidation.requireTimestamp(createdAt, "createdAt");
        applicationVersion = DomainValidation.requireText(applicationVersion, "applicationVersion");
        files = List.copyOf(Objects.requireNonNull(files, "files"));

        Set<String> paths = new HashSet<>();
        for (BackupFileEntry file : files) {
            if (!paths.add(file.path())) {
                throw new IllegalArgumentException("Duplicate backup path: " + file.path());
            }
        }
    }

    public long totalBytes() {
        return files.stream().mapToLong(BackupFileEntry::sizeBytes).sum();
    }
}
