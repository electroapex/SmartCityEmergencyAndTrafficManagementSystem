package com.smartcity.persistence.backup;

import com.smartcity.common.exceptions.DataAccessException;
import com.smartcity.common.utilities.AppVersion;
import com.smartcity.persistence.StorageFiles;
import com.smartcity.persistence.json.JsonFileStore;
import com.smartcity.persistence.json.StorageInitializer;
import com.smartcity.persistence.json.StorageLayout;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.Instant;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.stream.Stream;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;
import java.util.zip.ZipOutputStream;

/**
 * Creates and validates full backups of the application data directory.
 *
 * <p>A backup is either a timestamped directory or a {@code .zip} archive. Both
 * contain {@code manifest.json} with the size and SHA-256 of every data file.
 * Validation checks the manifest, file presence, sizes and checksums before a
 * restore is allowed to touch active data.</p>
 */
public final class BackupService {

    static final String MANIFEST_FILE = "manifest.json";

    private static final DateTimeFormatter TIMESTAMP =
            DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss").withZone(ZoneOffset.UTC);
    private static final int MAX_LABEL_LENGTH = 40;

    private final StorageLayout layout;
    private final JsonFileStore fileStore;
    private final StorageInitializer initializer;

    public BackupService(
            StorageLayout layout,
            JsonFileStore fileStore,
            StorageInitializer initializer) {
        this.layout = Objects.requireNonNull(layout, "layout");
        this.fileStore = Objects.requireNonNull(fileStore, "fileStore");
        this.initializer = Objects.requireNonNull(initializer, "initializer");
    }

    public BackupResult createBackup(String label, boolean compress) {
        initializer.initialize();
        Instant createdAt = Instant.now();
        List<BackupFileEntry> entries = new ArrayList<>();
        for (Path file : listDataFiles()) {
            entries.add(entryFor(file));
        }
        entries.sort(Comparator.comparing(BackupFileEntry::path));
        BackupManifest manifest = new BackupManifest(
                BackupManifest.CURRENT_FORMAT_VERSION,
                createdAt,
                AppVersion.version(),
                entries);

        String baseName = "backup-" + TIMESTAMP.format(createdAt) + labelSuffix(label);
        try {
            if (compress) {
                Path target = uniquePath(layout.backupsDirectory().resolve(baseName + ".zip"));
                writeZip(target, manifest, entries);
                return new BackupResult(target, entries.size(), manifest.totalBytes(), createdAt, true);
            }
            Path target = uniquePath(layout.backupsDirectory().resolve(baseName));
            writeDirectory(target, manifest, entries);
            return new BackupResult(target, entries.size(), manifest.totalBytes(), createdAt, false);
        } catch (IOException exception) {
            throw new DataAccessException("Unable to create backup: " + exception.getMessage(), exception);
        }
    }

    public BackupInspection inspect(Path backupPath) {
        Objects.requireNonNull(backupPath, "backupPath");
        Path path = backupPath.toAbsolutePath().normalize();
        if (Files.isDirectory(path)) {
            return inspectDirectory(path);
        }
        if (Files.isRegularFile(path)) {
            return inspectZip(path);
        }
        throw new DataAccessException("Backup not found: " + path);
    }

    /**
     * Lists restorable backups (directories and .zip archives), newest first.
     */
    public List<Path> listBackups() {
        initializer.initialize();
        Path backups = layout.backupsDirectory();
        try (Stream<Path> entries = Files.list(backups)) {
            return entries
                    .filter(path -> Files.isDirectory(path)
                            || path.getFileName().toString().endsWith(".zip"))
                    .filter(path -> !path.getFileName().toString().startsWith("."))
                    .sorted(Comparator.reverseOrder())
                    .toList();
        } catch (IOException exception) {
            throw new DataAccessException(
                    "Unable to list backups in " + backups + ": " + exception.getMessage(), exception);
        }
    }

    public void extract(BackupInspection inspection, Path stagingDirectory) {
        Objects.requireNonNull(inspection, "inspection");
        Objects.requireNonNull(stagingDirectory, "stagingDirectory");
        try {
            Files.createDirectories(stagingDirectory);
            if (inspection.compressed()) {
                extractZip(inspection, stagingDirectory);
            } else {
                extractDirectory(inspection, stagingDirectory);
            }
        } catch (IOException exception) {
            throw new DataAccessException("Unable to extract backup: " + exception.getMessage(), exception);
        }
    }

    private List<Path> listDataFiles() {
        Path root = layout.root();
        Path backups = layout.backupsDirectory();
        try (Stream<Path> walk = Files.walk(root)) {
            return walk.filter(Files::isRegularFile)
                    .filter(path -> !path.startsWith(backups))
                    .filter(path -> !path.getFileName().toString().endsWith(".tmp"))
                    .sorted()
                    .toList();
        } catch (IOException exception) {
            throw new DataAccessException(
                    "Unable to scan data directory " + root + ": " + exception.getMessage(), exception);
        }
    }

    private BackupFileEntry entryFor(Path file) {
        try {
            Path relative = layout.root().relativize(file);
            return new BackupFileEntry(
                    relative.toString().replace('\\', '/'),
                    Files.size(file),
                    Checksums.sha256(file));
        } catch (IOException exception) {
            throw new DataAccessException(
                    "Unable to read data file " + file + ": " + exception.getMessage(), exception);
        }
    }

    private void writeDirectory(Path target, BackupManifest manifest, List<BackupFileEntry> entries)
            throws IOException {
        Path staging = Files.createTempDirectory(layout.backupsDirectory(), ".backup-");
        boolean moved = false;
        try {
            for (BackupFileEntry entry : entries) {
                Path destination = staging.resolve(entry.path());
                Files.createDirectories(destination.getParent());
                Files.copy(
                        layout.root().resolve(entry.path()),
                        destination,
                        StandardCopyOption.REPLACE_EXISTING);
            }
            fileStore.write(staging.resolve(MANIFEST_FILE), manifest);
            StorageFiles.moveAtomically(staging, target);
            moved = true;
        } finally {
            if (!moved) {
                StorageFiles.deleteRecursivelyQuietly(staging);
            }
        }
    }

    private void writeZip(Path target, BackupManifest manifest, List<BackupFileEntry> entries)
            throws IOException {
        Path temporary = Files.createTempFile(layout.backupsDirectory(), ".backup-", ".zip");
        boolean moved = false;
        try {
            try (OutputStream output = Files.newOutputStream(temporary);
                 ZipOutputStream zip = new ZipOutputStream(output)) {
                zip.putNextEntry(new ZipEntry(MANIFEST_FILE));
                zip.write(fileStore.toJsonBytes(manifest));
                zip.closeEntry();

                for (BackupFileEntry entry : entries) {
                    zip.putNextEntry(new ZipEntry(entry.path()));
                    Files.copy(layout.root().resolve(entry.path()), zip);
                    zip.closeEntry();
                }
            }
            StorageFiles.moveAtomically(temporary, target);
            moved = true;
        } finally {
            if (!moved) {
                Files.deleteIfExists(temporary);
            }
        }
    }

    private BackupInspection inspectDirectory(Path directory) {
        Path manifestPath = directory.resolve(MANIFEST_FILE);
        BackupManifest manifest = fileStore.read(manifestPath, BackupManifest.class)
                .orElseThrow(() -> new DataAccessException(
                        "Invalid backup " + directory + ": missing " + MANIFEST_FILE));
        validateManifest(manifest, directory);

        for (BackupFileEntry entry : manifest.files()) {
            Path file = safeResolve(directory, entry.path());
            if (!Files.isRegularFile(file)) {
                throw new DataAccessException(
                        "Invalid backup " + directory + ": missing file " + entry.path());
            }
            verifyFile(file, entry, directory);
        }
        return new BackupInspection(directory, manifest, false);
    }

    private BackupInspection inspectZip(Path archive) {
        try (ZipFile zip = new ZipFile(archive.toFile())) {
            ZipEntry manifestEntry = zip.getEntry(MANIFEST_FILE);
            if (manifestEntry == null) {
                throw new DataAccessException(
                        "Invalid backup " + archive + ": missing " + MANIFEST_FILE);
            }

            BackupManifest manifest;
            try (InputStream input = zip.getInputStream(manifestEntry)) {
                manifest = fileStore.fromJson(input, BackupManifest.class);
            } catch (DataAccessException exception) {
                throw new DataAccessException(
                        "Invalid backup manifest in " + archive + ": " + exception.getMessage(), exception);
            }
            validateManifest(manifest, archive);

            for (BackupFileEntry entry : manifest.files()) {
                ZipEntry zipEntry = zip.getEntry(entry.path());
                if (zipEntry == null) {
                    throw new DataAccessException(
                            "Invalid backup " + archive + ": missing entry " + entry.path());
                }
                if (zipEntry.getSize() >= 0 && zipEntry.getSize() != entry.sizeBytes()) {
                    throw new DataAccessException(
                            "Invalid backup " + archive + ": size mismatch for " + entry.path());
                }
                try (InputStream input = zip.getInputStream(zipEntry)) {
                    String hash = Checksums.sha256(input);
                    if (!hash.equals(entry.sha256())) {
                        throw new DataAccessException(
                                "Invalid backup " + archive + ": checksum mismatch for " + entry.path());
                    }
                }
            }
            return new BackupInspection(archive, manifest, true);
        } catch (IOException exception) {
            throw new DataAccessException(
                    "Unable to read backup archive " + archive + ": " + exception.getMessage(), exception);
        }
    }

    private void extractDirectory(BackupInspection inspection, Path staging) throws IOException {
        for (BackupFileEntry entry : inspection.manifest().files()) {
            Path source = safeResolve(inspection.location(), entry.path());
            Path destination = safeResolve(staging, entry.path());
            Files.createDirectories(destination.getParent());
            Files.copy(source, destination, StandardCopyOption.REPLACE_EXISTING);
            verifyFile(destination, entry, inspection.location());
        }
    }

    private void extractZip(BackupInspection inspection, Path staging) throws IOException {
        try (ZipFile zip = new ZipFile(inspection.location().toFile())) {
            for (BackupFileEntry entry : inspection.manifest().files()) {
                ZipEntry zipEntry = zip.getEntry(entry.path());
                if (zipEntry == null) {
                    throw new DataAccessException(
                            "Invalid backup " + inspection.location() + ": missing entry " + entry.path());
                }
                Path destination = safeResolve(staging, entry.path());
                Files.createDirectories(destination.getParent());
                try (InputStream input = zip.getInputStream(zipEntry)) {
                    Files.copy(input, destination, StandardCopyOption.REPLACE_EXISTING);
                }
                verifyFile(destination, entry, inspection.location());
            }
        }
    }

    private void verifyFile(Path file, BackupFileEntry entry, Path backupLocation) {
        try {
            if (Files.size(file) != entry.sizeBytes()) {
                throw new DataAccessException(
                        "Invalid backup " + backupLocation + ": size mismatch for " + entry.path());
            }
            if (!Checksums.sha256(file).equals(entry.sha256())) {
                throw new DataAccessException(
                        "Invalid backup " + backupLocation + ": checksum mismatch for " + entry.path());
            }
        } catch (IOException exception) {
            throw new DataAccessException(
                    "Unable to validate backup file " + file + ": " + exception.getMessage(), exception);
        }
    }

    private static Path safeResolve(Path base, String relativePath) {
        Path resolved = base.resolve(relativePath).normalize();
        if (!resolved.startsWith(base.normalize())) {
            throw new DataAccessException("Backup path escapes its root: " + relativePath);
        }
        return resolved;
    }

    private static void validateManifest(BackupManifest manifest, Path location) {
        if (manifest.formatVersion() != BackupManifest.CURRENT_FORMAT_VERSION) {
            throw new DataAccessException(
                    "Unsupported backup format version " + manifest.formatVersion()
                            + " in " + location + " (expected "
                            + BackupManifest.CURRENT_FORMAT_VERSION + ")");
        }
        for (BackupFileEntry file : manifest.files()) {
            if (file.path().equals("backups") || file.path().startsWith("backups/")) {
                throw new DataAccessException(
                        "Backup " + location + " contains the reserved path '" + file.path() + "'");
            }
        }
    }

    private static String labelSuffix(String label) {
        if (label == null || label.isBlank()) {
            return "";
        }
        String sanitized = label.trim().toLowerCase(Locale.ROOT)
                .replaceAll("[^a-z0-9._-]+", "-")
                .replaceAll("^-+|-+$", "");
        if (sanitized.length() > MAX_LABEL_LENGTH) {
            sanitized = sanitized.substring(0, MAX_LABEL_LENGTH);
        }
        return sanitized.isEmpty() ? "" : "-" + sanitized;
    }

    private static Path uniquePath(Path desired) {
        if (!Files.exists(desired)) {
            return desired;
        }
        String name = desired.getFileName().toString();
        int dot = name.lastIndexOf('.');
        String base = dot > 0 ? name.substring(0, dot) : name;
        String extension = dot > 0 ? name.substring(dot) : "";
        for (int index = 1; ; index++) {
            Path candidate = desired.resolveSibling(base + "-" + index + extension);
            if (!Files.exists(candidate)) {
                return candidate;
            }
        }
    }
}
