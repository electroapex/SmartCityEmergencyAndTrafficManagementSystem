package com.smartcity.persistence.repositories;

import com.smartcity.common.exceptions.DataAccessException;
import com.smartcity.common.exceptions.DuplicateEntityException;
import com.smartcity.common.exceptions.EntityNotFoundException;
import com.smartcity.domain.enums.EmergencyPriority;
import com.smartcity.domain.enums.EmergencyStatus;
import com.smartcity.domain.models.EmergencyCall;
import com.smartcity.persistence.json.JsonFileStore;
import com.smartcity.persistence.json.JsonMapperFactory;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class JsonCollectionStoreTest {

    private static final Instant CREATED_AT = Instant.parse("2026-12-23T10:00:00Z");

    @TempDir
    Path tempDirectory;

    private JsonFileStore fileStore;
    private Path file;
    private JsonCollectionStore<EmergencyCall> store;

    @BeforeEach
    void setUp() {
        fileStore = new JsonFileStore(JsonMapperFactory.create());
        file = tempDirectory.resolve("emergency_calls.json");
        store = new JsonCollectionStore<>(
                fileStore, file, EmergencyCall.class, EmergencyCall::callId);
    }

    @Test
    void missingFileStartsEmpty() {
        assertTrue(store.findAll().isEmpty());
        assertTrue(store.findById("EM-001").isEmpty());
        assertEquals(0, store.count());
    }

    @Test
    void savesAndFindsRecords() {
        store.save(call("EM-001", EmergencyStatus.PENDING));

        assertEquals(1, store.count());
        assertTrue(store.existsById("EM-001"));
        assertEquals("EM-001", store.findById("EM-001").orElseThrow().callId());
        assertEquals(1, store.findAll().size());
    }

    @Test
    void rejectsDuplicateIdentifiers() {
        store.save(call("EM-001", EmergencyStatus.PENDING));

        assertThrows(DuplicateEntityException.class,
                () -> store.save(call("EM-001", EmergencyStatus.DISPATCHED)));
    }

    @Test
    void updatesExistingRecords() {
        store.save(call("EM-001", EmergencyStatus.PENDING));

        store.update(call("EM-001", EmergencyStatus.COMPLETED));

        assertEquals(EmergencyStatus.COMPLETED,
                store.findById("EM-001").orElseThrow().status());
    }

    @Test
    void rejectsUpdatingMissingRecords() {
        assertThrows(EntityNotFoundException.class,
                () -> store.update(call("EM-404", EmergencyStatus.PENDING)));
    }

    @Test
    void deletesRecords() {
        store.save(call("EM-001", EmergencyStatus.PENDING));

        assertTrue(store.deleteById("EM-001"));
        assertFalse(store.deleteById("EM-001"));
        assertTrue(store.findAll().isEmpty());
    }

    @Test
    void rejectsDuplicateIdentifiersAlreadyPresentInTheFile() {
        fileStore.writeList(file, List.of(
                call("EM-001", EmergencyStatus.PENDING),
                call("EM-001", EmergencyStatus.DISPATCHED)));

        DataAccessException exception = assertThrows(DataAccessException.class, store::findAll);

        assertTrue(exception.getMessage().contains("Duplicate id 'EM-001'"));
    }

    @Test
    void corruptedFileIsReportedAndNeverOverwritten() throws IOException {
        Files.writeString(file, "{ broken");

        assertThrows(DataAccessException.class, store::findAll);
        assertThrows(DataAccessException.class,
                () -> store.save(call("EM-001", EmergencyStatus.PENDING)));

        assertEquals("{ broken", Files.readString(file));
    }

    private static EmergencyCall call(String id, EmergencyStatus status) {
        return new EmergencyCall(
                id,
                "Ali Khan",
                "0300-1234567",
                "Chest pain",
                "Main St 12",
                EmergencyPriority.CRITICAL,
                CREATED_AT,
                status);
    }
}
