package com.smartcity.domain.interfaces;

import com.smartcity.domain.models.HealthCheckResult;

/**
 * A single, independently runnable health probe.
 */
@FunctionalInterface
public interface HealthCheck {

    HealthCheckResult check();
}
