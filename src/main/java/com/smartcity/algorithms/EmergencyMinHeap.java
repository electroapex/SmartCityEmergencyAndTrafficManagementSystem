package com.smartcity.algorithms;

import com.smartcity.domain.models.EmergencyCall;

import java.util.Collection;
import java.util.List;
import java.util.NoSuchElementException;
import java.util.Objects;

/**
 * Hand-written binary min-heap for emergency dispatch.
 *
 * <p>Ordering uses {@link EmergencyOrdering}: priority level first, then the
 * monotonically increasing arrival sequence. Delegates to the shared
 * {@link BinaryMinHeap}; no {@code java.util.PriorityQueue} or third-party heap
 * is used.</p>
 */
public final class EmergencyMinHeap {

    private final BinaryMinHeap<EmergencyCall> heap;

    public EmergencyMinHeap() {
        this.heap = new BinaryMinHeap<>(EmergencyOrdering.INSTANCE);
    }

    public EmergencyMinHeap(int initialCapacity) {
        this.heap = new BinaryMinHeap<>(initialCapacity, EmergencyOrdering.INSTANCE);
    }

    /** Builds a valid heap from an existing collection in O(n) using heapify. */
    public EmergencyMinHeap(Collection<EmergencyCall> calls) {
        Objects.requireNonNull(calls, "calls");
        this.heap = new BinaryMinHeap<>(calls, EmergencyOrdering.INSTANCE);
    }

    public void insert(EmergencyCall call) {
        heap.insert(call);
    }

    public EmergencyCall extractMin() {
        return heap.extractMin();
    }

    public EmergencyCall peekMin() {
        return heap.peekMin();
    }

    /** Restores the heap property over the whole array in O(n). */
    public void heapify() {
        heap.heapify();
    }

    public boolean isEmpty() {
        return heap.isEmpty();
    }

    public int size() {
        return heap.size();
    }

    public void clear() {
        heap.clear();
    }

    /** Removes one matching element and repairs the heap. */
    public boolean remove(EmergencyCall call) {
        return heap.remove(call);
    }

    /** Read-only snapshot in heap-array order, for inspection screens. */
    public List<EmergencyCall> asList() {
        return heap.asList();
    }

    public static int parentIndex(int index) {
        return BinaryMinHeap.parentIndex(index);
    }

    public static int leftChildIndex(int index) {
        return BinaryMinHeap.leftChildIndex(index);
    }

    public static int rightChildIndex(int index) {
        return BinaryMinHeap.rightChildIndex(index);
    }
}
