package com.smartcity.algorithms;

import org.junit.jupiter.api.Test;

import java.util.Comparator;
import java.util.List;
import java.util.NoSuchElementException;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class BinaryMinHeapTest {

    private final Comparator<Integer> natural = Comparator.naturalOrder();

    @Test
    void extractsElementsInAscendingOrder() {
        BinaryMinHeap<Integer> heap = new BinaryMinHeap<>(natural);
        for (int value : List.of(9, 3, 7, 1, 5, 2, 8, 4, 6)) {
            heap.insert(value);
        }

        assertEquals(9, heap.size());
        assertEquals(1, heap.peekMin());
        for (int expected = 1; expected <= 9; expected++) {
            assertEquals(expected, heap.extractMin());
        }
        assertTrue(heap.isEmpty());
        assertThrows(NoSuchElementException.class, heap::peekMin);
        assertThrows(NoSuchElementException.class, heap::extractMin);
    }

    @Test
    void heapifyBuildsAValidHeapFromUnsortedInput() {
        BinaryMinHeap<String> heap = new BinaryMinHeap<>(
                List.of("delta", "alpha", "charlie", "bravo", "echo"), String::compareTo);

        assertEquals("alpha", heap.peekMin());
        assertEquals(List.of("alpha", "bravo", "charlie", "delta", "echo"),
                java.util.stream.Stream.generate(heap::extractMin).limit(5).toList());
    }

    @Test
    void removeArbitraryElementRepairsTheHeap() {
        BinaryMinHeap<Integer> heap = new BinaryMinHeap<>(natural);
        for (int value : List.of(5, 2, 9, 1, 7, 3)) {
            heap.insert(value);
        }

        assertTrue(heap.remove(2));
        assertFalse(heap.remove(99));
        assertEquals(List.of(1, 3, 5, 7, 9),
                java.util.stream.Stream.generate(heap::extractMin).limit(5).toList());
    }

    @Test
    void clearAndIndexHelpersWork() {
        BinaryMinHeap<Integer> heap = new BinaryMinHeap<>(2, natural);
        heap.insert(4);
        heap.insert(2);
        heap.clear();

        assertTrue(heap.isEmpty());
        assertEquals(0, heap.size());
        assertEquals(0, BinaryMinHeap.parentIndex(1));
        assertEquals(1, BinaryMinHeap.leftChildIndex(0));
        assertEquals(2, BinaryMinHeap.rightChildIndex(0));
        assertThrows(IllegalArgumentException.class, () -> BinaryMinHeap.parentIndex(0));
        assertThrows(IllegalArgumentException.class, () -> BinaryMinHeap.leftChildIndex(-1));
        assertThrows(IllegalArgumentException.class, () -> new BinaryMinHeap<>(0, natural));
    }
}
