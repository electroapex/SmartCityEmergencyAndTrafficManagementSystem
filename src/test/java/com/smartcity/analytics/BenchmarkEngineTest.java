package com.smartcity.analytics;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class BenchmarkEngineTest {

    @Test
    void datasetGeneratorIsDeterministic() {
        assertEquals(
                BenchmarkDatasetGenerator.trafficSignals(5, 90, 123L),
                BenchmarkDatasetGenerator.trafficSignals(5, 90, 123L));
        assertEquals(
                BenchmarkDatasetGenerator.cacheKeys(10, 456L),
                BenchmarkDatasetGenerator.cacheKeys(10, 456L));
        assertEquals(
                BenchmarkDatasetGenerator.messageText(50, 789L),
                BenchmarkDatasetGenerator.messageText(50, 789L));
    }

    @Test
    void runsAllBenchmarksAndGeneratesReports() {
        BenchmarkEngine engine = new BenchmarkEngine();
        List<BenchmarkResult> results = engine.runAll();

        assertEquals(6, results.size());
        for (BenchmarkResult result : results) {
            assertTrue(result.verified());
            assertTrue(result.metrics().iterations() >= 1);
            assertTrue(result.metrics().medianNanos() >= 0L);
        }

        String markdown = BenchmarkReportGenerator.toMarkdown(results);
        String csv = BenchmarkReportGenerator.toCsv(results);
        assertTrue(markdown.contains("GreedyTrafficOptimizer"));
        assertTrue(markdown.contains("HospitalLRUCache"));
        assertTrue(csv.startsWith("suite,algorithm,datasetSize"));
    }
}
