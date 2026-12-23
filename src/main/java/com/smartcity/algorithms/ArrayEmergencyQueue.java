package com.smartcity.algorithms;

import com.smartcity.domain.models.EmergencyCall;

import java.util.ArrayList;
import java.util.List;
import java.util.NoSuchElementException;
import java.util.Objects;

/**
 * Deliberately simple array-backed priority queue used as the benchmark
 * baseline. Insertion is O(1); extraction scans for the minimum in O(n).
 */
public final class ArrayEmergencyQueue {

    private final List<EmergencyCall> elements = new ArrayList<>();

    public void insert(EmergencyCall call) {
        elements.add(Objects.requireNonNull(call, "call"));
    }

    public EmergencyCall extractMin() {
        if (elements.isEmpty()) {
            throw new NoSuchElementException("The emergency queue is empty");
        }
        int minimum = 0;
        for (int index = 1; index < elements.size(); index++) {
            if (EmergencyOrdering.INSTANCE.compare(elements.get(index), elements.get(minimum)) < 0) {
                minimum = index;
            }
        }
        EmergencyCall result = elements.get(minimum);
        int last = elements.size() - 1;
        elements.set(minimum, elements.get(last));
        elements.remove(last);
        return result;
    }

    public int size() {
        return elements.size();
    }

    public boolean isEmpty() {
        return elements.isEmpty();
    }

    public void clear() {
        elements.clear();
    }
}
