package com.smartcity.domain.models;

import com.smartcity.domain.enums.HealthStatus;

import java.util.Objects;

/**
 * Result of one health probe.
 */
public record HealthCheckResult(String name, HealthStatus status, String message) {

    public HealthCheckResult {
        Objects.requireNonNull(name, "name");
        Objects.requireNonNull(status, "status");
        if (name.isBlank()) {
            throw new IllegalArgumentException("name must not be blank");
        }
        message = message == null ? "" : message;
    }
}
