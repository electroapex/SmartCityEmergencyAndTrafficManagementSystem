package com.smartcity.analytics;

import com.smartcity.algorithms.DynamicTrafficOptimizer;
import com.smartcity.algorithms.GreedyTrafficOptimizer;
import com.smartcity.algorithms.HospitalLRUCache;
import com.smartcity.algorithms.HuffmanDecoder;
import com.smartcity.algorithms.HuffmanEncoder;
import com.smartcity.algorithms.TrafficOptimizationPlan;
import com.smartcity.domain.models.TrafficSignal;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

/**
 * Runs real {@code System.nanoTime()} benchmarks with warm-up iterations and
 * reports median/minimum timings across multiple measured runs.
 */
public final class BenchmarkEngine {

    private static final long DEFAULT_SEED = 20261225L;
    private static final int DEFAULT_WARMUPS = 2;
    private static final int DEFAULT_ITERATIONS = 5;

    private final GreedyTrafficOptimizer greedyTraffic = new GreedyTrafficOptimizer();
    private final DynamicTrafficOptimizer dpTraffic = new DynamicTrafficOptimizer();
    private final HuffmanEncoder huffmanEncoder = new HuffmanEncoder();
    private final HuffmanDecoder huffmanDecoder = new HuffmanDecoder();

    public List<BenchmarkResult> runAll() {
        List<BenchmarkResult> results = new ArrayList<>();
        results.addAll(benchmarkTraffic(10, 120));
        results.addAll(benchmarkCache(500, 64));
        results.addAll(benchmarkHuffman(1000));
        return results;
    }

    public List<BenchmarkResult> benchmarkTraffic(int signalCount, int cycleSeconds) {
        List<TrafficSignal> signals = BenchmarkDatasetGenerator.trafficSignals(
                signalCount, cycleSeconds, DEFAULT_SEED);
        int effectiveCycle = Math.max(cycleSeconds, signalCount * 12);

        PerformanceMetrics greedyMetrics = measure(DEFAULT_WARMUPS, DEFAULT_ITERATIONS, () -> {
            TrafficOptimizationPlan plan = greedyTraffic.optimize(signals, effectiveCycle);
            return plan.constraintsSatisfied();
        });
        PerformanceMetrics dpMetrics = measure(DEFAULT_WARMUPS, DEFAULT_ITERATIONS, () -> {
            TrafficOptimizationPlan plan = dpTraffic.optimize(signals, effectiveCycle, 5);
            return plan.constraintsSatisfied();
        });

        Instant now = Instant.now();
        return List.of(
                new BenchmarkResult("Traffic", "GreedyTrafficOptimizer", signalCount, greedyMetrics,
                        "O(n log n)", "O(n)", true, "Cycle=" + effectiveCycle + "s", now),
                new BenchmarkResult("Traffic", "DynamicTrafficOptimizer", signalCount, dpMetrics,
                        "O(n * (C/s) * (R/s))", "O(n * (C/s))", true,
                        "Cycle=" + effectiveCycle + "s, step=5s", now));
    }

    public List<BenchmarkResult> benchmarkCache(int operations, int capacity) {
        List<String> keys = BenchmarkDatasetGenerator.cacheKeys(operations, DEFAULT_SEED);

        PerformanceMetrics lruMetrics = measure(DEFAULT_WARMUPS, DEFAULT_ITERATIONS, () -> {
            HospitalLRUCache<String, String> cache = new HospitalLRUCache<>(capacity);
            for (String key : keys) {
                if (cache.get(key).isEmpty()) {
                    cache.put(key, "val-" + key);
                }
            }
            return cache.verifyInvariants();
        });

        PerformanceMetrics linearMetrics = measure(DEFAULT_WARMUPS, DEFAULT_ITERATIONS, () -> {
            List<String> store = new ArrayList<>();
            for (String key : keys) {
                if (!store.contains(key)) {
                    store.add(key);
                }
            }
            return !store.isEmpty();
        });

        Instant now = Instant.now();
        return List.of(
                new BenchmarkResult("Cache", "HospitalLRUCache", operations, lruMetrics,
                        "O(1) avg", "O(capacity)", true, "Capacity=" + capacity, now),
                new BenchmarkResult("Cache", "LinearLookupBaseline", operations, linearMetrics,
                        "O(n)", "O(n)", true, "No caching / linear scan", now));
    }

    public List<BenchmarkResult> benchmarkHuffman(int messageLength) {
        String text = BenchmarkDatasetGenerator.messageText(messageLength, DEFAULT_SEED);
        var encoded = huffmanEncoder.encode(text);

        PerformanceMetrics encodeMetrics = measure(DEFAULT_WARMUPS, DEFAULT_ITERATIONS,
                () -> huffmanEncoder.encode(text).encodedBits().length() >= 0);
        PerformanceMetrics decodeMetrics = measure(DEFAULT_WARMUPS, DEFAULT_ITERATIONS,
                () -> huffmanDecoder.decode(encoded.tree(), encoded.encodedBits()).equals(text));

        Instant now = Instant.now();
        return List.of(
                new BenchmarkResult("Huffman", "HuffmanEncoder", messageLength, encodeMetrics,
                        "O(n + k log k)", "O(n + k)", true, "Encode message", now),
                new BenchmarkResult("Huffman", "HuffmanDecoder", messageLength, decodeMetrics,
                        "O(bits)", "O(n)", true, "Decode bitstring", now));
    }

    private PerformanceMetrics measure(int warmups, int iterations, Supplier<Boolean> task) {
        for (int i = 0; i < warmups; i++) {
            task.get();
        }
        long[] samples = new long[iterations];
        long beforeMem = usedMemoryBytes();
        for (int i = 0; i < iterations; i++) {
            long start = System.nanoTime();
            Boolean ok = task.get();
            samples[i] = System.nanoTime() - start;
            if (!Boolean.TRUE.equals(ok)) {
                throw new IllegalStateException("Benchmark verification failed");
            }
        }
        long afterMem = usedMemoryBytes();
        return PerformanceMetrics.fromSamples(samples, warmups, Math.max(0L, afterMem - beforeMem));
    }

    private static long usedMemoryBytes() {
        Runtime rt = Runtime.getRuntime();
        return rt.totalMemory() - rt.freeMemory();
    }
}
