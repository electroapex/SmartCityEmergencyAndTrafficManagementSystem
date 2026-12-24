package com.smartcity.algorithms;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.NoSuchElementException;
import java.util.Objects;

/**
 * Hand-written generic binary min-heap backed by a growable array.
 *
 * <p>Shared by {@link EmergencyMinHeap} (dispatch ordering) and the Phase 08
 * shortest-path algorithms. No {@code java.util.PriorityQueue} or third-party
 * heap is used. Insert and extract are O(log n), peek is O(1), and bulk
 * construction via heapify is O(n).</p>
 *
 * @param <T> element type
 */
public final class BinaryMinHeap<T> {

    private static final int DEFAULT_CAPACITY = 16;

    private final Comparator<? super T> comparator;
    private Object[] elements;
    private int size;

    public BinaryMinHeap(Comparator<? super T> comparator) {
        this(DEFAULT_CAPACITY, comparator);
    }

    public BinaryMinHeap(int initialCapacity, Comparator<? super T> comparator) {
        if (initialCapacity <= 0) {
            throw new IllegalArgumentException("initialCapacity must be positive");
        }
        this.comparator = Objects.requireNonNull(comparator, "comparator");
        this.elements = new Object[initialCapacity];
    }

    /** Builds a valid heap from an existing collection in O(n) using heapify. */
    public BinaryMinHeap(Collection<T> items, Comparator<? super T> comparator) {
        this.comparator = Objects.requireNonNull(comparator, "comparator");
        Objects.requireNonNull(items, "items");
        this.elements = new Object[Math.max(DEFAULT_CAPACITY, items.size())];
        for (T item : items) {
            elements[size++] = Objects.requireNonNull(item, "item");
        }
        heapify();
    }

    public void insert(T value) {
        Objects.requireNonNull(value, "value");
        ensureCapacity(size + 1);
        elements[size] = value;
        size++;
        bubbleUp(size - 1);
    }

    @SuppressWarnings("unchecked")
    public T extractMin() {
        if (isEmpty()) {
            throw new NoSuchElementException("The heap is empty");
        }
        T minimum = (T) elements[0];
        int lastIndex = size - 1;
        elements[0] = elements[lastIndex];
        elements[lastIndex] = null;
        size = lastIndex;
        if (size > 0) {
            bubbleDown(0);
        }
        return minimum;
    }

    @SuppressWarnings("unchecked")
    public T peekMin() {
        if (isEmpty()) {
            throw new NoSuchElementException("The heap is empty");
        }
        return (T) elements[0];
    }

    /** Restores the heap property over the whole array in O(n). */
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

    /** Removes one matching element and repairs the heap in O(n + log n). */
    public boolean remove(T value) {
        Objects.requireNonNull(value, "value");
        int index = indexOf(value);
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

        @SuppressWarnings("unchecked")
        T moved = (T) elements[index];
        if (index > 0) {
            @SuppressWarnings("unchecked")
            T parent = (T) elements[parentIndex(index)];
            if (comparator.compare(moved, parent) < 0) {
                bubbleUp(index);
                return true;
            }
        }
        bubbleDown(index);
        return true;
    }

    /** Read-only snapshot in heap-array order, for inspection screens. */
    public List<T> asList() {
        List<T> snapshot = new ArrayList<>(size);
        for (int index = 0; index < size; index++) {
            @SuppressWarnings("unchecked")
            T element = (T) elements[index];
            snapshot.add(element);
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

    @SuppressWarnings("unchecked")
    private void bubbleUp(int index) {
        int current = index;
        while (current > 0) {
            int parent = parentIndex(current);
            T child = (T) elements[current];
            T parentValue = (T) elements[parent];
            if (comparator.compare(child, parentValue) >= 0) {
                break;
            }
            swap(current, parent);
            current = parent;
        }
    }

    @SuppressWarnings("unchecked")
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
                    && comparator.compare((T) elements[right], (T) elements[left]) < 0) {
                smallest = right;
            }
            if (comparator.compare((T) elements[current], (T) elements[smallest]) <= 0) {
                return;
            }
            swap(current, smallest);
            current = smallest;
        }
    }

    private void swap(int first, int second) {
        Object temporary = elements[first];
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

    private int indexOf(T value) {
        for (int index = 0; index < size; index++) {
            if (Objects.equals(elements[index], value)) {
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
