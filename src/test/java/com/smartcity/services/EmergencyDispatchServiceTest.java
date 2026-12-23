package com.smartcity.services;

import com.smartcity.common.exceptions.DomainRuleException;
import com.smartcity.domain.enums.EmergencyPriority;
import com.smartcity.domain.enums.EmergencyStatus;
import com.smartcity.domain.models.EmergencyCall;
import com.smartcity.persistence.json.JsonFileStore;
import com.smartcity.persistence.json.JsonMapperFactory;
import com.smartcity.persistence.json.StorageLayout;
import com.smartcity.persistence.repositories.EmergencyRepository;
import com.smartcity.persistence.repositories.JsonEmergencyRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.time.Instant;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class EmergencyDispatchServiceTest {

    @TempDir
    Path tempDirectory;

    private EmergencyRepository repository;
    private EmergencyService emergencyService;
    private EmergencyDispatchService dispatchService;

    @BeforeEach
    void setUp() {
        StorageLayout layout = new StorageLayout(tempDirectory.resolve("data"));
        JsonFileStore fileStore = new JsonFileStore(JsonMapperFactory.create());
        repository = new JsonEmergencyRepository(fileStore, layout);
        emergencyService = new EmergencyService(repository);
        dispatchService = new EmergencyDispatchService(emergencyService);
    }

    @Test
    void addCallInsertsIntoTheQueueAndPersists() {
        EmergencyCall first = add(EmergencyPriority.CRITICAL);
        EmergencyCall second = add(EmergencyPriority.NORMAL);

        assertEquals(1, first.arrivalSequence());
        assertEquals(2, second.arrivalSequence());
        assertEquals(2, dispatchService.queueSize());
        assertEquals(first.callId(), dispatchService.peekNext().orElseThrow().callId());
        assertEquals(EmergencyStatus.PENDING,
                repository.findById(first.callId()).orElseThrow().status());
    }

    @Test
    void dispatchNextExtractsTheMinimumAndPersistsStatus() {
        EmergencyCall normal = add(EmergencyPriority.NORMAL);
        EmergencyCall critical = add(EmergencyPriority.CRITICAL);

        EmergencyCall dispatched = dispatchService.dispatchNext();

        assertEquals(critical.callId(), dispatched.callId());
        assertEquals(EmergencyStatus.DISPATCHED, dispatched.status());
        assertEquals(1, dispatchService.queueSize());
        assertEquals(normal.callId(), dispatchService.peekNext().orElseThrow().callId());
        assertEquals(EmergencyStatus.DISPATCHED,
                repository.findById(critical.callId()).orElseThrow().status());
    }

    @Test
    void equalPrioritiesDispatchInFifoOrder() {
        EmergencyCall first = add(EmergencyPriority.NORMAL);
        EmergencyCall second = add(EmergencyPriority.NORMAL);

        assertEquals(first.callId(), dispatchService.dispatchNext().callId());
        assertEquals(second.callId(), dispatchService.dispatchNext().callId());
    }

    @Test
    void emptyQueueRejectsDispatch() {
        assertThrows(DomainRuleException.class, dispatchService::dispatchNext);
    }

    @Test
    void cancelPendingRemovesFromHeap() {
        EmergencyCall critical = add(EmergencyPriority.CRITICAL);
        EmergencyCall serious = add(EmergencyPriority.SERIOUS);
        EmergencyCall normal = add(EmergencyPriority.NORMAL);

        EmergencyCall cancelled = dispatchService.cancel(serious.callId());

        assertEquals(EmergencyStatus.CANCELLED, cancelled.status());
        assertEquals(2, dispatchService.queueSize());
        assertFalse(dispatchService.heapSnapshot().stream()
                .anyMatch(call -> call.callId().equals(serious.callId())));
        assertEquals(critical.callId(), dispatchService.dispatchNext().callId());
        assertEquals(normal.callId(), dispatchService.dispatchNext().callId());
    }

    @Test
    void cancelDispatchedCallDoesNotTouchTheHeap() {
        EmergencyCall dispatched = add(EmergencyPriority.CRITICAL);
        EmergencyCall waiting = add(EmergencyPriority.SERIOUS);
        dispatchService.dispatchNext();

        EmergencyCall cancelled = dispatchService.cancel(dispatched.callId());

        assertEquals(EmergencyStatus.CANCELLED, cancelled.status());
        assertEquals(1, dispatchService.queueSize());
        assertEquals(waiting.callId(), dispatchService.peekNext().orElseThrow().callId());
    }

    @Test
    void restartRecoveryRebuildsOnlyPendingCalls() {
        add(EmergencyPriority.CRITICAL);
        EmergencyCall serious = add(EmergencyPriority.SERIOUS);
        EmergencyCall normal = add(EmergencyPriority.NORMAL);
        dispatchService.dispatchNext();
        dispatchService.cancel(normal.callId());

        EmergencyDispatchService restarted = new EmergencyDispatchService(emergencyService);

        assertEquals(1, restarted.queueSize());
        assertEquals(serious.callId(), restarted.peekNext().orElseThrow().callId());
    }

    @Test
    void restartRecoveryPreservesPriorityAndFifo() {
        EmergencyCall firstNormal = add(EmergencyPriority.NORMAL);
        add(EmergencyPriority.CRITICAL);
        EmergencyCall secondNormal = add(EmergencyPriority.NORMAL);

        EmergencyDispatchService restarted = new EmergencyDispatchService(emergencyService);

        assertEquals(EmergencyPriority.CRITICAL, restarted.dispatchNext().priority());
        assertEquals(firstNormal.callId(), restarted.dispatchNext().callId());
        assertEquals(secondNormal.callId(), restarted.dispatchNext().callId());
    }

    @Test
    void legacyRecordsAreNormalizedByCreationTime() {
        Instant base = Instant.parse("2026-01-01T00:00:00Z");
        repository.save(legacy("EM-001", base.plusSeconds(10)));
        repository.save(legacy("EM-002", base.plusSeconds(5)));

        EmergencyDispatchService restarted = new EmergencyDispatchService(emergencyService);

        long firstSequence = repository.findById("EM-001").orElseThrow().arrivalSequence();
        long secondSequence = repository.findById("EM-002").orElseThrow().arrivalSequence();
        assertTrue(firstSequence > 0);
        assertTrue(secondSequence > 0);
        assertFalse(firstSequence == secondSequence);
        assertEquals("EM-002", restarted.peekNext().orElseThrow().callId());
    }

    @Test
    void overviewReportsQueueAndStatusCounts() {
        add(EmergencyPriority.CRITICAL);
        add(EmergencyPriority.SERIOUS);
        add(EmergencyPriority.NORMAL);
        dispatchService.dispatchNext();

        EmergencyDispatchService.EmergencyOverview overview = dispatchService.overview();

        assertEquals(3, overview.totalCalls());
        assertEquals(2, overview.pendingCalls());
        assertEquals(1, overview.dispatchedCalls());
        assertEquals(1, overview.seriousQueued());
        assertEquals(1, overview.normalQueued());
        assertFalse(overview.recentCalls().isEmpty());
    }

    @Test
    void heapSnapshotExposesTheArrayOrder() {
        add(EmergencyPriority.NORMAL);
        add(EmergencyPriority.CRITICAL);

        List<EmergencyCall> snapshot = dispatchService.heapSnapshot();

        assertEquals(2, snapshot.size());
        assertEquals(dispatchService.peekNext().orElseThrow(), snapshot.get(0));
    }

    private EmergencyCall add(EmergencyPriority priority) {
        return dispatchService.addCall(
                "Caller", "0300-1234567", "Description", "Location", priority);
    }

    private static EmergencyCall legacy(String id, Instant createdAt) {
        return new EmergencyCall(
                id,
                "Caller " + id,
                "0300-1234567",
                "Description",
                "Location",
                EmergencyPriority.NORMAL,
                createdAt,
                EmergencyStatus.PENDING);
    }
}
