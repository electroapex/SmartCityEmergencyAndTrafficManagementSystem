package com.smartcity.analytics;

import java.util.Arrays;

/**
 * Aggregated timing metrics from multiple timed iterations after warm-up.
 */
public record PerformanceMetrics(
        long minNanos,
        long medianNanos,
        long meanNanos,
        long maxNanos,
        int iterations,
        int warmups,
        long estimatedMemoryBytes) {

    public static PerformanceMetrics fromSamples(long[] samples, int warmups, long memoryBytes) {
        if (samples.length == 0) {
            return new PerformanceMetrics(0L, 0L, 0L, 0L, 0, warmups, Math.max(0L, memoryBytes));
        }
        long[] sorted = Arrays.copyOf(samples, samples.length);
        Arrays.sort(sorted);
        long sum = 0L;
        for (long s : sorted) {
            sum += s;
        }
        long median = sorted.length % 2 == 1
                ? sorted[sorted.length / 2]
                : (sorted[sorted.length / 2 - 1] + sorted[sorted.length / 2]) / 2L;
        return new PerformanceMetrics(
                sorted[0],
                median,
                sum / sorted.length,
                sorted[sorted.length - 1],
                sorted.length,
                warmups,
                Math.max(0L, memoryBytes));
    }

    public double medianMillis() {
        return medianNanos / 1_000_000.0;
    }

    public double minMillis() {
        return minNanos / 1_000_000.0;
    }
}
