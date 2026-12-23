package com.smartcity.persistence.backup;

import com.smartcity.common.exceptions.DataAccessException;
import com.smartcity.persistence.StorageFiles;
import com.smartcity.persistence.json.StorageInitializer;
import com.smartcity.persistence.json.StorageLayout;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Stream;

/**
 * Restores a validated backup over the active data directory.
 *
 * <p>The current data is first captured in a mandatory pre-restore backup.
 * Restored data is staged and then swapped into place. If the swap fails, the
 * displaced data is moved back; if rollback itself fails, the error names both
 * recovery locations.</p>
 */
public final class RestoreService {

    private static final String RESERVED_DIRECTORY = "backups";

    private final StorageLayout layout;
    private final BackupService backupService;
    private final StorageInitializer initializer;

    public RestoreService(
            StorageLayout layout,
            BackupService backupService,
            StorageInitializer initializer) {
        this.layout = Objects.requireNonNull(layout, "layout");
        this.backupService = Objects.requireNonNull(backupService, "backupService");
        this.initializer = Objects.requireNonNull(initializer, "initializer");
    }

    public RestoreResult restore(Path backupPath, boolean dryRun) {
        BackupInspection inspection = backupService.inspect(backupPath);
        if (dryRun) {
            return new RestoreResult(
                    inspection.location(), Optional.empty(), inspection.fileCount(), true, Instant.now());
        }

        initializer.initialize();
        Path staging = null;
        try {
            staging = Files.createTempDirectory(layout.backupsDirectory(), ".restore-");
            backupService.extract(inspection, staging);

            Path safetyBackup = backupService.createBackup("pre-restore", false).location();
            applyStaging(staging, safetyBackup);
            initializer.initialize();

            return new RestoreResult(
                    inspection.location(), Optional.of(safetyBackup), inspection.fileCount(), false, Instant.now());
        } catch (IOException exception) {
            throw new DataAccessException("Restore failed: " + exception.getMessage(), exception);
        } finally {
            if (staging != null) {
                StorageFiles.deleteRecursivelyQuietly(staging);
            }
        }
    }

    private void applyStaging(Path staging, Path safetyBackup) {
        Path root = layout.root();
        Path backups = layout.backupsDirectory();
        Path displaced = backups.resolve(".restore-displaced-" + UUID.randomUUID());
        List<Path> displacedOriginals = new ArrayList<>();
        List<Path> installed = new ArrayList<>();

        try {
            Files.createDirectories(displaced);

            try (Stream<Path> children = Files.list(root)) {
                for (Path child : children.filter(path -> !path.equals(backups)).toList()) {
                    Path target = displaced.resolve(child.getFileName().toString());
                    StorageFiles.moveAtomically(child, target);
                    displacedOriginals.add(child);
                }
            }

            try (Stream<Path> children = Files.list(staging)) {
                for (Path child : children.toList()) {
                    if (RESERVED_DIRECTORY.equals(child.getFileName().toString())) {
                        throw new DataAccessException(
                                "A backup must not contain the reserved '" + RESERVED_DIRECTORY + "' directory");
                    }
                    Path target = root.resolve(child.getFileName().toString());
                    StorageFiles.moveAtomically(child, target);
                    installed.add(target);
                }
            }
        } catch (IOException | RuntimeException failure) {
            RuntimeException rollbackFailure = rollback(installed, displacedOriginals, displaced);
            if (rollbackFailure == null) {
                StorageFiles.deleteRecursivelyQuietly(displaced);
                throw new DataAccessException(
                        "Restore failed; previous data was restored. Safety backup: " + safetyBackup,
                        failure);
            }
            failure.addSuppressed(rollbackFailure);
            throw new DataAccessException(
                    "Restore failed and automatic rollback was incomplete. Recover from "
                            + safetyBackup + " or " + displaced,
                    failure);
        }

        StorageFiles.deleteRecursivelyQuietly(displaced);
    }

    private static RuntimeException rollback(
            List<Path> installed, List<Path> displacedOriginals, Path displaced) {
        RuntimeException failure = null;

        for (int index = installed.size() - 1; index >= 0; index--) {
            try {
                StorageFiles.deleteRecursively(installed.get(index));
            } catch (IOException exception) {
                failure = accumulate(failure, exception);
            }
        }

        for (int index = displacedOriginals.size() - 1; index >= 0; index--) {
            Path original = displacedOriginals.get(index);
            Path saved = displaced.resolve(original.getFileName().toString());
            try {
                StorageFiles.moveAtomically(saved, original);
            } catch (IOException exception) {
                failure = accumulate(failure, exception);
            }
        }
        return failure;
    }

    private static RuntimeException accumulate(RuntimeException existing, Exception next) {
        if (existing == null) {
            return new DataAccessException("Rollback step failed: " + next.getMessage(), next);
        }
        existing.addSuppressed(next);
        return existing;
    }
}
