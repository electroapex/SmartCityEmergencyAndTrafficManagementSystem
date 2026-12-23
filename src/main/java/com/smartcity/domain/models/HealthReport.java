package com.smartcity.domain.models;

import com.smartcity.domain.enums.HealthStatus;

import java.util.List;
import java.util.Objects;

/**
 * Aggregate result of all health probes run in one pass.
 */
public record HealthReport(String checkedAt, List<HealthCheckResult> checks) {

    public HealthReport {
        Objects.requireNonNull(checkedAt, "checkedAt");
        checks = List.copyOf(Objects.requireNonNull(checks, "checks"));
    }

    /**
     * Worst status wins: any DOWN makes the report DOWN, otherwise any
     * DEGRADED makes it DEGRADED.
     */
    public HealthStatus overallStatus() {
        if (checks.stream().anyMatch(check -> check.status() == HealthStatus.DOWN)) {
            return HealthStatus.DOWN;
        }
        if (checks.stream().anyMatch(check -> check.status() == HealthStatus.DEGRADED)) {
            return HealthStatus.DEGRADED;
        }
        return HealthStatus.UP;
    }

    public long count(HealthStatus status) {
        return checks.stream().filter(check -> check.status() == status).count();
    }
}
