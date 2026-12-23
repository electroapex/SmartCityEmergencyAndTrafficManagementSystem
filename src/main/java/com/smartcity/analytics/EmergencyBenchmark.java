package com.smartcity.analytics;

import com.smartcity.algorithms.ArrayEmergencyQueue;
import com.smartcity.algorithms.EmergencyMinHeap;
import com.smartcity.domain.enums.EmergencyPriority;
import com.smartcity.domain.enums.EmergencyStatus;
import com.smartcity.domain.models.EmergencyCall;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * Measures the custom min-heap against a simple array-based priority queue on
 * identical datasets. Every number is produced by a real execution; nothing is
 * hardcoded.
 */
public final class EmergencyBenchmark {

    public static final List<Integer> DEFAULT_SIZES = List.of(100, 1_000, 10_000);

    private static final int REPETITIONS = 3;
    private static final long SEED = 42L;
    private static final Instant BASE_TIME = Instant.parse("2026-01-01T00:00:00Z");

    public List<BenchmarkResult> run() {
        return run(DEFAULT_SIZES);
    }

    public List<BenchmarkResult> run(List<Integer> sizes) {
        if (sizes == null || sizes.isEmpty()) {
            throw new IllegalArgumentException("sizes must not be empty");
        }
        List<BenchmarkResult> results = new ArrayList<>();
        for (int size : sizes) {
            if (size <= 0) {
                throw new IllegalArgumentException("Benchmark sizes must be positive");
            }
            List<EmergencyCall> dataset = dataset(size);
            Measurement heap = measureHeap(dataset);
            Measurement array = measureArray(dataset);
            results.add(new BenchmarkResult(
                    size,
                    heap.insertNanos(), heap.extractNanos(), heap.totalNanos(),
                    array.insertNanos(), array.extractNanos(), array.totalNanos()));
        }
        return List.copyOf(results);
    }

    /**
     * Identical calls (same priorities, sequences and objects) for both
     * implementations.
     */
    static List<EmergencyCall> dataset(int size) {
        Random random = new Random(SEED + size);
        EmergencyPriority[] priorities = EmergencyPriority.values();
        List<EmergencyCall> calls = new ArrayList<>(size);
        for (int index = 0; index < size; index++) {
            calls.add(new EmergencyCall(
                    String.format("EM-%05d", index + 1),
                    "Caller " + index,
                    "0300-1234567",
                    "Emergency description " + index,
                    "Location " + index,
                    priorities[random.nextInt(priorities.length)],
                    BASE_TIME.plusSeconds(index),
                    index + 1L,
                    EmergencyStatus.PENDING));
        }
        return List.copyOf(calls);
    }

    private static Measurement measureHeap(List<EmergencyCall> dataset) {
        long bestInsert = Long.MAX_VALUE;
        long bestExtract = Long.MAX_VALUE;
        long bestTotal = Long.MAX_VALUE;

        for (int repetition = 0; repetition < REPETITIONS; repetition++) {
            EmergencyMinHeap heap = new EmergencyMinHeap(dataset.size());
            long start = System.nanoTime();
            for (EmergencyCall call : dataset) {
                heap.insert(call);
            }
            long insert = System.nanoTime() - start;

            start = System.nanoTime();
            while (!heap.isEmpty()) {
                heap.extractMin();
            }
            long extract = System.nanoTime() - start;

            bestInsert = Math.min(bestInsert, insert);
            bestExtract = Math.min(bestExtract, extract);
            bestTotal = Math.min(bestTotal, insert + extract);
        }
        return new Measurement(bestInsert, bestExtract, bestTotal);
    }

    private static Measurement measureArray(List<EmergencyCall> dataset) {
        long bestInsert = Long.MAX_VALUE;
        long bestExtract = Long.MAX_VALUE;
        long bestTotal = Long.MAX_VALUE;

        for (int repetition = 0; repetition < REPETITIONS; repetition++) {
            ArrayEmergencyQueue queue = new ArrayEmergencyQueue();
            long start = System.nanoTime();
            for (EmergencyCall call : dataset) {
                queue.insert(call);
            }
            long insert = System.nanoTime() - start;

            start = System.nanoTime();
            while (!queue.isEmpty()) {
                queue.extractMin();
            }
            long extract = System.nanoTime() - start;

            bestInsert = Math.min(bestInsert, insert);
            bestExtract = Math.min(bestExtract, extract);
            bestTotal = Math.min(bestTotal, insert + extract);
        }
        return new Measurement(bestInsert, bestExtract, bestTotal);
    }

    private record Measurement(long insertNanos, long extractNanos, long totalNanos) {
    }

    public record BenchmarkResult(
            int size,
            long heapInsertNanos,
            long heapExtractNanos,
            long heapTotalNanos,
            long arrayInsertNanos,
            long arrayExtractNanos,
            long arrayTotalNanos) {

        public BenchmarkResult {
            if (size <= 0) {
                throw new IllegalArgumentException("size must be positive");
            }
            if (heapInsertNanos < 0 || heapExtractNanos < 0 || heapTotalNanos < 0
                    || arrayInsertNanos < 0 || arrayExtractNanos < 0 || arrayTotalNanos < 0) {
                throw new IllegalArgumentException("durations must not be negative");
            }
        }

        public double heapTotalMillis() {
            return heapTotalNanos / 1_000_000.0;
        }

        public double arrayTotalMillis() {
            return arrayTotalNanos / 1_000_000.0;
        }
    }
}
