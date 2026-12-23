package com.smartcity.persistence.backup;

import com.smartcity.common.exceptions.DataAccessException;
import com.smartcity.domain.enums.EmergencyPriority;
import com.smartcity.domain.enums.EmergencyStatus;
import com.smartcity.domain.models.EmergencyCall;
import com.smartcity.persistence.json.JsonFileStore;
import com.smartcity.persistence.json.JsonMapperFactory;
import com.smartcity.persistence.json.StorageInitializer;
import com.smartcity.persistence.json.StorageLayout;
import com.smartcity.persistence.repositories.JsonEmergencyRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.List;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class BackupRestoreServiceTest {

    private static final Instant TIMESTAMP = Instant.parse("2026-12-23T10:00:00Z");

    @TempDir
    Path tempDirectory;

    private StorageLayout layout;
    private JsonFileStore fileStore;
    private BackupService backupService;
    private RestoreService restoreService;
    private JsonEmergencyRepository emergencyRepository;

    @BeforeEach
    void setUp() {
        layout = new StorageLayout(tempDirectory.resolve("data"));
        fileStore = new JsonFileStore(JsonMapperFactory.create());
        StorageInitializer initializer = new StorageInitializer(layout, fileStore);
        backupService = new BackupService(layout, fileStore, initializer);
        restoreService = new RestoreService(layout, backupService, initializer);
        emergencyRepository = new JsonEmergencyRepository(fileStore, layout);
    }

    @Test
    void createsAndValidatesDirectoryBackup() {
        emergencyRepository.save(call(EmergencyStatus.PENDING));

        BackupResult result = backupService.createBackup("test", false);

        assertTrue(Files.isDirectory(result.location()));
        assertFalse(result.compressed());
        assertTrue(result.fileCount() >= 1);
        BackupInspection inspection = backupService.inspect(result.location());
        assertEquals(result.fileCount(), inspection.fileCount());
        assertFalse(inspection.compressed());
    }

    @Test
    void createsAndValidatesZipBackup() {
        emergencyRepository.save(call(EmergencyStatus.PENDING));

        BackupResult result = backupService.createBackup("zip", true);

        assertTrue(result.compressed());
        assertTrue(result.location().toString().endsWith(".zip"));
        BackupInspection inspection = backupService.inspect(result.location());
        assertTrue(inspection.compressed());
        assertEquals(result.fileCount(), inspection.fileCount());
    }

    @Test
    void restoresDirectoryBackupAndKeepsAPreRestoreCopy() throws IOException {
        emergencyRepository.save(call(EmergencyStatus.PENDING));
        Path backup = backupService.createBackup("before", false).location();
        emergencyRepository.update(call(EmergencyStatus.COMPLETED));

        RestoreResult result = restoreService.restore(backup, false);

        assertFalse(result.dryRun());
        assertTrue(result.preRestoreBackup().isPresent());
        assertEquals(EmergencyStatus.PENDING,
                emergencyRepository.findById("EM-001").orElseThrow().status());

        Path safetyFile = result.preRestoreBackup().orElseThrow()
                .resolve(layout.root().relativize(layout.emergencyCallsFile()));
        List<EmergencyCall> safetyData = fileStore.readList(safetyFile, EmergencyCall.class);
        assertEquals(EmergencyStatus.COMPLETED, safetyData.get(0).status());
    }

    @Test
    void restoresZipBackup() {
        emergencyRepository.save(call(EmergencyStatus.PENDING));
        Path backup = backupService.createBackup(null, true).location();
        emergencyRepository.update(call(EmergencyStatus.COMPLETED));

        restoreService.restore(backup, false);

        assertEquals(EmergencyStatus.PENDING,
                emergencyRepository.findById("EM-001").orElseThrow().status());
    }

    @Test
    void dryRunValidatesWithoutChangingAnything() throws IOException {
        emergencyRepository.save(call(EmergencyStatus.PENDING));
        Path backup = backupService.createBackup("dry", false).location();
        emergencyRepository.update(call(EmergencyStatus.COMPLETED));
        long backupsBefore = countBackups();

        RestoreResult result = restoreService.restore(backup, true);

        assertTrue(result.dryRun());
        assertTrue(result.preRestoreBackup().isEmpty());
        assertEquals(EmergencyStatus.COMPLETED,
                emergencyRepository.findById("EM-001").orElseThrow().status());
        assertEquals(backupsBefore, countBackups());
    }

    @Test
    void rejectsACorruptedBackupWithoutTouchingActiveData() throws IOException {
        emergencyRepository.save(call(EmergencyStatus.PENDING));
        Path backup = backupService.createBackup("corrupt", false).location();
        Path backedUpEmergencyFile = backup.resolve(
                layout.root().relativize(layout.emergencyCallsFile()));
        Files.writeString(backedUpEmergencyFile, "[]");
        emergencyRepository.update(call(EmergencyStatus.COMPLETED));
        long backupsBefore = countBackups();

        assertThrows(DataAccessException.class, () -> restoreService.restore(backup, false));

        assertEquals(EmergencyStatus.COMPLETED,
                emergencyRepository.findById("EM-001").orElseThrow().status());
        assertEquals(backupsBefore, countBackups());
    }

    @Test
    void rejectsAMissingBackup() {
        assertThrows(DataAccessException.class,
                () -> restoreService.restore(tempDirectory.resolve("missing"), false));
    }

    private long countBackups() throws IOException {
        if (!Files.isDirectory(layout.backupsDirectory())) {
            return 0;
        }
        try (Stream<Path> entries = Files.list(layout.backupsDirectory())) {
            return entries.count();
        }
    }

    private static EmergencyCall call(EmergencyStatus status) {
        return new EmergencyCall(
                "EM-001",
                "Ali Khan",
                "0300-1234567",
                "Chest pain",
                "Main St 12",
                EmergencyPriority.CRITICAL,
                TIMESTAMP,
                status);
    }
}
