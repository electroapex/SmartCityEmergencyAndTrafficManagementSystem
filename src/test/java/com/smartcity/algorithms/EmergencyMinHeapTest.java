package com.smartcity.algorithms;

import com.smartcity.domain.enums.EmergencyPriority;
import com.smartcity.domain.enums.EmergencyStatus;
import com.smartcity.domain.models.EmergencyCall;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.NoSuchElementException;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class EmergencyMinHeapTest {

    private static final Instant BASE = Instant.parse("2026-01-01T00:00:00Z");

    @Test
    void insertsAndExtractsInPriorityOrder() {
        EmergencyMinHeap heap = new EmergencyMinHeap();
        heap.insert(call("EM-1", EmergencyPriority.NORMAL, 1));
        heap.insert(call("EM-2", EmergencyPriority.CRITICAL, 2));
        heap.insert(call("EM-3", EmergencyPriority.SERIOUS, 3));
        heap.insert(call("EM-4", EmergencyPriority.CRITICAL, 4));

        assertEquals(List.of("EM-2", "EM-4", "EM-3", "EM-1"), drain(heap));
    }

    @Test
    void equalPrioritiesPreserveArrivalOrder() {
        EmergencyMinHeap heap = new EmergencyMinHeap();
        heap.insert(call("EM-3", EmergencyPriority.NORMAL, 3));
        heap.insert(call("EM-1", EmergencyPriority.NORMAL, 1));
        heap.insert(call("EM-2", EmergencyPriority.NORMAL, 2));

        assertEquals(List.of("EM-1", "EM-2", "EM-3"), drain(heap));
    }

    @Test
    void heapifyBuildsAValidHeapFromUnsortedInput() {
        List<EmergencyCall> calls = List.of(
                call("EM-3", EmergencyPriority.NORMAL, 3),
                call("EM-1", EmergencyPriority.CRITICAL, 1),
                call("EM-5", EmergencyPriority.SERIOUS, 5),
                call("EM-2", EmergencyPriority.CRITICAL, 2),
                call("EM-4", EmergencyPriority.SERIOUS, 4));

        EmergencyMinHeap heap = new EmergencyMinHeap(calls);

        assertEquals("EM-1", heap.peekMin().callId());
        assertEquals(List.of("EM-1", "EM-2", "EM-4", "EM-5", "EM-3"), drain(heap));
    }

    @Test
    void removeRepairsTheHeapProperty() {
        EmergencyMinHeap heap = new EmergencyMinHeap();
        EmergencyCall target = call("EM-3", EmergencyPriority.SERIOUS, 3);
        heap.insert(call("EM-1", EmergencyPriority.NORMAL, 1));
        heap.insert(target);
        heap.insert(call("EM-2", EmergencyPriority.CRITICAL, 2));
        heap.insert(call("EM-4", EmergencyPriority.CRITICAL, 4));

        assertTrue(heap.remove(target));
        assertFalse(heap.remove(target));

        assertEquals(List.of("EM-2", "EM-4", "EM-1"), drain(heap));
    }

    @Test
    void emptyHeapRejectsPeekAndExtract() {
        EmergencyMinHeap heap = new EmergencyMinHeap();

        assertTrue(heap.isEmpty());
        assertEquals(0, heap.size());
        assertThrows(NoSuchElementException.class, heap::peekMin);
        assertThrows(NoSuchElementException.class, heap::extractMin);
    }

    @Test
    void singleElementHeapWorks() {
        EmergencyMinHeap heap = new EmergencyMinHeap();
        EmergencyCall call = call("EM-1", EmergencyPriority.CRITICAL, 1);
        heap.insert(call);

        assertEquals(call, heap.peekMin());
        assertEquals(call, heap.extractMin());
        assertTrue(heap.isEmpty());
    }

    @Test
    void growsBeyondTheInitialCapacity() {
        EmergencyMinHeap heap = new EmergencyMinHeap(2);
        for (int index = 1; index <= 100; index++) {
            heap.insert(call("EM-" + index, EmergencyPriority.NORMAL, index));
        }

        assertEquals(100, heap.size());
        List<String> drained = drain(heap);
        assertEquals(100, drained.size());
        assertEquals("EM-1", drained.get(0));
        assertEquals("EM-100", drained.get(99));
    }

    @Test
    void largeShuffledDatasetExtractsInTotalOrder() {
        Random random = new Random(7);
        List<EmergencyCall> calls = new ArrayList<>();
        EmergencyPriority[] priorities = EmergencyPriority.values();
        for (int index = 0; index < 1000; index++) {
            calls.add(call("EM-" + index, priorities[random.nextInt(priorities.length)], index + 1L));
        }
        Collections.shuffle(calls, random);

        EmergencyMinHeap heap = new EmergencyMinHeap(calls);

        EmergencyCall previous = null;
        int count = 0;
        while (!heap.isEmpty()) {
            EmergencyCall current = heap.extractMin();
            if (previous != null) {
                assertTrue(EmergencyOrdering.INSTANCE.compare(previous, current) <= 0);
            }
            previous = current;
            count++;
        }
        assertEquals(1000, count);
    }

    @Test
    void clearEmptiesTheHeap() {
        EmergencyMinHeap heap = new EmergencyMinHeap();
        heap.insert(call("EM-1", EmergencyPriority.NORMAL, 1));

        heap.clear();

        assertTrue(heap.isEmpty());
        assertTrue(heap.asList().isEmpty());
    }

    @Test
    void asListIsAnImmutableSnapshotInArrayOrder() {
        EmergencyMinHeap heap = new EmergencyMinHeap();
        heap.insert(call("EM-2", EmergencyPriority.SERIOUS, 2));
        heap.insert(call("EM-1", EmergencyPriority.CRITICAL, 1));

        List<EmergencyCall> snapshot = heap.asList();

        assertEquals(2, snapshot.size());
        assertEquals("EM-1", snapshot.get(0).callId());
        assertThrows(UnsupportedOperationException.class,
                () -> snapshot.add(call("EM-3", EmergencyPriority.NORMAL, 3)));
        assertEquals(2, heap.size());
    }

    @Test
    void indexCalculationsMatchTheArrayHeapFormulas() {
        assertEquals(0, EmergencyMinHeap.parentIndex(1));
        assertEquals(0, EmergencyMinHeap.parentIndex(2));
        assertEquals(1, EmergencyMinHeap.parentIndex(3));
        assertEquals(1, EmergencyMinHeap.leftChildIndex(0));
        assertEquals(2, EmergencyMinHeap.rightChildIndex(0));
        assertEquals(7, EmergencyMinHeap.leftChildIndex(3));
        assertEquals(8, EmergencyMinHeap.rightChildIndex(3));

        assertThrows(IllegalArgumentException.class, () -> EmergencyMinHeap.parentIndex(0));
        assertThrows(IllegalArgumentException.class, () -> EmergencyMinHeap.leftChildIndex(-1));
    }

    private static List<String> drain(EmergencyMinHeap heap) {
        List<String> ids = new ArrayList<>();
        while (!heap.isEmpty()) {
            ids.add(heap.extractMin().callId());
        }
        return ids;
    }

    private static EmergencyCall call(String id, EmergencyPriority priority, long sequence) {
        return new EmergencyCall(
                id,
                "Caller " + id,
                "0300-1234567",
                "Description " + id,
                "Location " + id,
                priority,
                BASE.plusSeconds(sequence),
                sequence,
                EmergencyStatus.PENDING);
    }
}
