package com.smartcity.algorithms;

import com.smartcity.domain.models.EmergencyCall;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.List;
import java.util.NoSuchElementException;
import java.util.Objects;

/**
 * Hand-written binary min-heap for emergency dispatch.
 *
 * <p>Ordering uses {@link EmergencyOrdering}: priority level first, then the
 * monotonically increasing arrival sequence. The backing store is a growable
 * array; no {@code java.util.PriorityQueue} or third-party heap is used.</p>
 */
public final class EmergencyMinHeap {

    private static final int DEFAULT_CAPACITY = 16;

    private EmergencyCall[] elements;
    private int size;

    public EmergencyMinHeap() {
        this(DEFAULT_CAPACITY);
    }

    public EmergencyMinHeap(int initialCapacity) {
        if (initialCapacity <= 0) {
            throw new IllegalArgumentException("initialCapacity must be positive");
        }
        this.elements = new EmergencyCall[initialCapacity];
    }

    /**
     * Builds a valid heap from an existing collection in O(n) using heapify.
     */
    public EmergencyMinHeap(Collection<EmergencyCall> calls) {
        Objects.requireNonNull(calls, "calls");
        this.elements = new EmergencyCall[Math.max(DEFAULT_CAPACITY, calls.size())];
        for (EmergencyCall call : calls) {
            elements[size++] = Objects.requireNonNull(call, "call");
        }
        heapify();
    }

    public void insert(EmergencyCall call) {
        Objects.requireNonNull(call, "call");
        ensureCapacity(size + 1);
        elements[size] = call;
        size++;
        bubbleUp(size - 1);
    }

    public EmergencyCall extractMin() {
        if (isEmpty()) {
            throw new NoSuchElementException("The emergency heap is empty");
        }
        EmergencyCall minimum = elements[0];
        int lastIndex = size - 1;
        elements[0] = elements[lastIndex];
        elements[lastIndex] = null;
        size = lastIndex;
        if (size > 0) {
            bubbleDown(0);
        }
        return minimum;
    }

    public EmergencyCall peekMin() {
        if (isEmpty()) {
            throw new NoSuchElementException("The emergency heap is empty");
        }
        return elements[0];
    }

    /**
     * Restores the heap property over the whole array in O(n).
     */
    public void heapify() {
        for (int index = size / 2 - 1; index >= 0; index--) {
            bubbleDown(index);
        }
    }

    public boolean isEmpty() {
        return size == 0;
    }

    public int size() {
        return size;
    }

    public void clear() {
        Arrays.fill(elements, 0, size, null);
        size = 0;
    }

    /**
     * Removes one matching element and repairs the heap by moving the last
     * element into its slot, then bubbling up or down as appropriate.
     */
    public boolean remove(EmergencyCall call) {
        Objects.requireNonNull(call, "call");
        int index = indexOf(call);
        if (index < 0) {
            return false;
        }
        int lastIndex = size - 1;
        if (index == lastIndex) {
            elements[lastIndex] = null;
            size = lastIndex;
            return true;
        }

        elements[index] = elements[lastIndex];
        elements[lastIndex] = null;
        size = lastIndex;

        if (index > 0
                && EmergencyOrdering.INSTANCE.compare(elements[index], elements[parentIndex(index)]) < 0) {
            bubbleUp(index);
        } else {
            bubbleDown(index);
        }
        return true;
    }

    /**
     * Read-only snapshot in heap-array order, for inspection screens.
     */
    public List<EmergencyCall> asList() {
        List<EmergencyCall> snapshot = new ArrayList<>(size);
        for (int index = 0; index < size; index++) {
            snapshot.add(elements[index]);
        }
        return List.copyOf(snapshot);
    }

    public static int parentIndex(int index) {
        if (index <= 0) {
            throw new IllegalArgumentException("The root has no parent");
        }
        return (index - 1) / 2;
    }

    public static int leftChildIndex(int index) {
        requireNonNegative(index);
        return 2 * index + 1;
    }

    public static int rightChildIndex(int index) {
        requireNonNegative(index);
        return 2 * index + 2;
    }

    private void bubbleUp(int index) {
        int current = index;
        while (current > 0) {
            int parent = parentIndex(current);
            if (EmergencyOrdering.INSTANCE.compare(elements[current], elements[parent]) >= 0) {
                break;
            }
            swap(current, parent);
            current = parent;
        }
    }

    private void bubbleDown(int index) {
        int current = index;
        while (true) {
            int left = leftChildIndex(current);
            if (left >= size) {
                return;
            }
            int smallest = left;
            int right = rightChildIndex(current);
            if (right < size
                    && EmergencyOrdering.INSTANCE.compare(elements[right], elements[left]) < 0) {
                smallest = right;
            }
            if (EmergencyOrdering.INSTANCE.compare(elements[current], elements[smallest]) <= 0) {
                return;
            }
            swap(current, smallest);
            current = smallest;
        }
    }

    private void swap(int first, int second) {
        EmergencyCall temporary = elements[first];
        elements[first] = elements[second];
        elements[second] = temporary;
    }

    private void ensureCapacity(int required) {
        if (required <= elements.length) {
            return;
        }
        int grown = elements.length + Math.max(1, elements.length / 2);
        elements = Arrays.copyOf(elements, Math.max(required, grown));
    }

    private int indexOf(EmergencyCall call) {
        for (int index = 0; index < size; index++) {
            if (Objects.equals(elements[index], call)) {
                return index;
            }
        }
        return -1;
    }

    private static void requireNonNegative(int index) {
        if (index < 0) {
            throw new IllegalArgumentException("index must not be negative");
        }
    }
}
