package com.smartcity.domain.models;

import com.smartcity.domain.enums.HealthStatus;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

class HealthReportTest {

    @Test
    void downWinsOverDegradedAndUp() {
        HealthReport report = new HealthReport("now", List.of(
                new HealthCheckResult("a", HealthStatus.UP, ""),
                new HealthCheckResult("b", HealthStatus.DEGRADED, ""),
                new HealthCheckResult("c", HealthStatus.DOWN, "")));

        assertEquals(HealthStatus.DOWN, report.overallStatus());
        assertEquals(1, report.count(HealthStatus.DEGRADED));
        assertEquals(1, report.count(HealthStatus.DOWN));
    }

    @Test
    void degradedWinsWhenNothingIsDown() {
        HealthReport report = new HealthReport("now", List.of(
                new HealthCheckResult("a", HealthStatus.UP, ""),
                new HealthCheckResult("b", HealthStatus.DEGRADED, "")));

        assertEquals(HealthStatus.DEGRADED, report.overallStatus());
    }

    @Test
    void allUpIsUp() {
        HealthReport report = new HealthReport("now", List.of(
                new HealthCheckResult("a", HealthStatus.UP, ""),
                new HealthCheckResult("b", HealthStatus.UP, "")));

        assertEquals(HealthStatus.UP, report.overallStatus());
    }
}
