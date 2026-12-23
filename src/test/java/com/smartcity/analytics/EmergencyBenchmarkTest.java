package com.smartcity.analytics;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class EmergencyBenchmarkTest {

    @Test
    void producesOneRealResultPerSize() {
        List<EmergencyBenchmark.BenchmarkResult> results =
                new EmergencyBenchmark().run(List.of(100, 1000));

        assertEquals(2, results.size());
        assertEquals(100, results.get(0).size());
        assertEquals(1000, results.get(1).size());
        for (EmergencyBenchmark.BenchmarkResult result : results) {
            assertTrue(result.heapInsertNanos() >= 0);
            assertTrue(result.heapExtractNanos() >= 0);
            assertTrue(result.heapTotalNanos() >= result.heapInsertNanos());
            assertTrue(result.heapTotalNanos() >= result.heapExtractNanos());
            assertTrue(result.arrayTotalNanos() >= result.arrayInsertNanos());
            assertTrue(result.arrayTotalNanos() >= result.arrayExtractNanos());
        }
    }

    @Test
    void datasetsAreDeterministic() {
        assertEquals(EmergencyBenchmark.dataset(100), EmergencyBenchmark.dataset(100));
    }

    @Test
    void rejectsEmptyOrNonPositiveSizes() {
        EmergencyBenchmark benchmark = new EmergencyBenchmark();
        assertThrows(IllegalArgumentException.class, () -> benchmark.run(List.of()));
        assertThrows(IllegalArgumentException.class, () -> benchmark.run(List.of(0)));
    }
}
