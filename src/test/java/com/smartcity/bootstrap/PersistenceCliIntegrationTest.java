package com.smartcity.bootstrap;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.smartcity.cli.formatters.Output;
import com.smartcity.config.ApplicationConfig;
import com.smartcity.config.ColorMode;
import com.smartcity.config.LogLevel;
import com.smartcity.domain.enums.CityArea;
import com.smartcity.domain.enums.EmergencyPriority;
import com.smartcity.domain.enums.EmergencyStatus;
import com.smartcity.domain.enums.HospitalStatus;
import com.smartcity.domain.enums.PatientStatus;
import com.smartcity.domain.enums.RoadStatus;
import com.smartcity.domain.models.EmergencyCall;
import com.smartcity.domain.models.Hospital;
import com.smartcity.domain.models.Patient;
import com.smartcity.domain.models.Road;
import com.smartcity.persistence.json.JsonFileStore;
import com.smartcity.persistence.json.JsonMapperFactory;
import com.smartcity.persistence.json.StorageLayout;
import com.smartcity.persistence.repositories.JsonEmergencyRepository;
import com.smartcity.persistence.repositories.JsonHospitalRepository;
import com.smartcity.persistence.repositories.JsonPatientRepository;
import com.smartcity.persistence.repositories.JsonRoadRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.PrintWriter;
import java.io.StringWriter;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.Comparator;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PersistenceCliIntegrationTest {

    private static final Instant TIMESTAMP = Instant.parse("2026-12-23T10:00:00Z");

    @TempDir
    Path tempDirectory;

    private StorageLayout layout;
    private JsonEmergencyRepository emergencyRepository;
    private JsonHospitalRepository hospitalRepository;
    private JsonPatientRepository patientRepository;
    private JsonRoadRepository roadRepository;

    @BeforeEach
    void setUp() {
        layout = new StorageLayout(tempDirectory.resolve("data"));
        JsonFileStore fileStore = new JsonFileStore(JsonMapperFactory.create());
        emergencyRepository = new JsonEmergencyRepository(fileStore, layout);
        hospitalRepository = new JsonHospitalRepository(fileStore, layout);
        patientRepository = new JsonPatientRepository(fileStore, layout);
        roadRepository = new JsonRoadRepository(fileStore, layout);
    }

    @Test
    void emptyRepositoriesRenderEmptyResults() {
        assertTrue(run("emergency", "list").standardOutput().contains("No emergency calls found."));
        assertTrue(run("hospital", "list").standardOutput().contains("No hospitals found."));
        assertTrue(run("road", "list").standardOutput().contains("No roads found."));
    }

    @Test
    void dataSurvivesAcrossApplicationRuns() {
        emergencyRepository.save(call());
        hospitalRepository.save(hospital());
        roadRepository.save(road());

        RunResult emergencies = run("emergency", "list");
        RunResult hospitals = run("hospital", "list");
        RunResult roads = run("road", "list");

        assertEquals(0, emergencies.exitCode());
        assertTrue(emergencies.standardOutput().contains("EM-001"));
        assertTrue(emergencies.standardOutput().contains("CRITICAL"));
        assertTrue(emergencies.standardOutput().contains("PENDING"));

        assertEquals(0, hospitals.exitCode());
        assertTrue(hospitals.standardOutput().contains("City General"));
        assertTrue(hospitals.standardOutput().contains("Gulberg"));
        assertTrue(hospitals.standardOutput().contains("5/20"));

        assertEquals(0, roads.exitCode());
        assertTrue(roads.standardOutput().contains("R-001"));
        assertTrue(roads.standardOutput().contains("12.5 km"));
        assertTrue(roads.standardOutput().contains("two-way"));
    }

    @Test
    void dataExportWritesPortableJson() throws Exception {
        hospitalRepository.save(hospital());
        Path exportFile = tempDirectory.resolve("export/city-data.json");

        RunResult first = run("data", "export", "-o", exportFile.toString());
        assertEquals(0, first.exitCode(), first.standardError());
        assertTrue(first.standardOutput().contains("Data exported"));

        JsonNode json = new ObjectMapper().readTree(exportFile.toFile());
        assertEquals(1, json.path("hospitals").size());
        Instant.parse(json.path("exportedAt").asText());
        assertTrue(json.path("emergencies").isArray());

        RunResult duplicate = run("data", "export", "-o", exportFile.toString());
        assertEquals(1, duplicate.exitCode());
        assertTrue(duplicate.standardError().contains("already exists"));

        RunResult overwrite = run("data", "export", "-o", exportFile.toString(), "--overwrite");
        assertEquals(0, overwrite.exitCode(), overwrite.standardError());
    }

    @Test
    void dataBackupAndRestoreRoundTrip() throws Exception {
        hospitalRepository.save(hospital());

        RunResult backup = run("data", "backup", "--label", "before-change", "--compress");
        assertEquals(0, backup.exitCode(), backup.standardError());
        Path backupArchive = newestBackup();
        assertTrue(backupArchive.toString().endsWith(".zip"));

        hospitalRepository.update(hospital().withStatus(HospitalStatus.CLOSED));
        assertTrue(run("hospital", "list").standardOutput().contains("CLOSED"));

        RunResult restore = run("data", "restore", "--source", backupArchive.toString());
        assertEquals(0, restore.exitCode(), restore.standardError());
        assertTrue(restore.standardOutput().contains("Restore completed"));
        assertTrue(restore.standardOutput().contains("Pre-restore backup"));

        RunResult hospitals = run("hospital", "list");
        assertTrue(hospitals.standardOutput().contains("OPERATIONAL"));
    }

    @Test
    void corruptedDataFileIsReportedAndPreserved() throws Exception {
        Files.createDirectories(layout.emergenciesDirectory());
        Files.writeString(layout.emergencyCallsFile(), "{ broken");

        RunResult result = run("emergency", "list");

        assertEquals(1, result.exitCode());
        assertTrue(result.standardError().contains("Corrupted JSON"));
        assertTrue(result.standardError().contains("left untouched"));
        assertEquals("{ broken", Files.readString(layout.emergencyCallsFile()));
    }

    @Test
    void restoreRejectsAnInvalidBackup() throws Exception {
        hospitalRepository.save(hospital());
        Path invalidBackup = tempDirectory.resolve("invalid-backup");
        Files.createDirectories(invalidBackup);

        RunResult result = run("data", "restore", "--source", invalidBackup.toString());

        assertEquals(1, result.exitCode());
        assertTrue(result.standardError().contains("Invalid backup"));
        assertTrue(result.standardError().contains("manifest.json"));
        assertEquals(1, hospitalRepository.count());
    }

    @Test
    void patientAdmissionUpdatesBothFilesThroughTheCli() {
        hospitalRepository.save(hospital());
        patientRepository.save(patient());

        RunResult result = run(
                "hospital", "patient", "-H", "H-001", "-p", "P-001", "-a", "ADMIT");

        assertEquals(0, result.exitCode(), result.standardError());
        assertTrue(result.standardOutput().contains("Patient admit completed"));
        assertTrue(result.standardOutput().contains("ADMITTED"));
        assertEquals(4, hospitalRepository.findById("H-001").orElseThrow().availableBeds());
        assertEquals(PatientStatus.ADMITTED,
                patientRepository.findById("P-001").orElseThrow().status());
    }

    private RunResult run(String... args) {
        ApplicationConfig config = new ApplicationConfig(
                "SmartCity Command Center",
                "test-version",
                tempDirectory.resolve("config.json"),
                false,
                layout.root(),
                layout.backupsDirectory(),
                tempDirectory.resolve("logs"),
                ColorMode.NEVER,
                LogLevel.WARN);

        StringWriter out = new StringWriter();
        StringWriter err = new StringWriter();
        Output output = new Output(new PrintWriter(out, true), new PrintWriter(err, true), false);

        try (ApplicationBootstrap bootstrap = new ApplicationBootstrap(config, output)) {
            int exitCode = bootstrap.run(args);
            return new RunResult(exitCode, out.toString(), err.toString());
        }
    }

    private Path newestBackup() throws Exception {
        try (Stream<Path> entries = Files.list(layout.backupsDirectory())) {
            return entries
                    .filter(path -> path.getFileName().toString().startsWith("backup-"))
                    .max(Comparator.comparing(path -> path.getFileName().toString()))
                    .orElseThrow();
        }
    }

    private static EmergencyCall call() {
        return new EmergencyCall(
                "EM-001", "Ali Khan", "0300-1234567", "Chest pain", "Main St 12",
                EmergencyPriority.CRITICAL, TIMESTAMP, EmergencyStatus.PENDING);
    }

    private static Hospital hospital() {
        return new Hospital(
                "H-001", "City General", CityArea.GULBERG,
                20, 5, 4, "042-1234567", HospitalStatus.OPERATIONAL);
    }

    private static Patient patient() {
        return new Patient(
                "P-001", "Sara Ahmed", 7, "H-002", TIMESTAMP, PatientStatus.DISCHARGED);
    }

    private static Road road() {
        return Road.bidirectional(
                "R-001", CityArea.GULBERG, CityArea.DHA, 12.5, 20, RoadStatus.OPEN, 1.2);
    }

    private record RunResult(int exitCode, String standardOutput, String standardError) {
    }
}
