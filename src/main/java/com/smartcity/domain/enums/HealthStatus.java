package com.smartcity.domain.enums;

/**
 * Outcome of a single health check.
 */
public enum HealthStatus {
    UP,
    DEGRADED,
    DOWN;

    public boolean isHealthy() {
        return this == UP;
    }
}
