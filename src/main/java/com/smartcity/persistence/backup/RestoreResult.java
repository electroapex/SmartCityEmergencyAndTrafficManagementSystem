package com.smartcity.persistence.backup;

import java.nio.file.Path;
import java.time.Instant;
import java.util.Objects;
import java.util.Optional;

/**
 * Result of a restore or a restore dry run.
 */
public record RestoreResult(
        Path source,
        Optional<Path> preRestoreBackup,
        int filesRestored,
        boolean dryRun,
        Instant completedAt) {

    public RestoreResult {
        source = Objects.requireNonNull(source, "source").toAbsolutePath().normalize();
        preRestoreBackup = Objects.requireNonNull(preRestoreBackup, "preRestoreBackup")
                .map(path -> path.toAbsolutePath().normalize());
        if (filesRestored < 0) {
            throw new IllegalArgumentException("filesRestored must not be negative");
        }
        completedAt = Objects.requireNonNull(completedAt, "completedAt");
    }
}
