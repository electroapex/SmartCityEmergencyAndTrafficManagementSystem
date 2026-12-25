package com.smartcity.analytics;

import java.time.Instant;
import java.util.Objects;

/**
 * Result of benchmarking one algorithm on a specific dataset size.
 */
public record BenchmarkResult(
        String suite,
        String algorithm,
        int datasetSize,
        PerformanceMetrics metrics,
        String theoreticalTime,
        String theoreticalSpace,
        boolean verified,
        String notes,
        Instant capturedAt) {

    public BenchmarkResult {
        Objects.requireNonNull(suite, "suite");
        Objects.requireNonNull(algorithm, "algorithm");
        Objects.requireNonNull(metrics, "metrics");
        Objects.requireNonNull(theoreticalTime, "theoreticalTime");
        Objects.requireNonNull(theoreticalSpace, "theoreticalSpace");
        Objects.requireNonNull(notes, "notes");
        Objects.requireNonNull(capturedAt, "capturedAt");
    }
}
