package com.smartcity.analytics;

import java.util.List;

/**
 * Formats benchmark results as Markdown, CSV, or JSON text.
 */
public final class BenchmarkReportGenerator {

    private BenchmarkReportGenerator() {
    }

    public static String toMarkdown(List<BenchmarkResult> results) {
        StringBuilder sb = new StringBuilder();
        sb.append("| Suite | Algorithm | Size | Median (ms) | Min (ms) | Time | Space | Verified |\n");
        sb.append("|---|---|---:|---:|---:|---|---|---|\n");
        for (BenchmarkResult r : results) {
            sb.append(String.format("| %s | %s | %d | %.3f | %.3f | %s | %s | %s |\n",
                    r.suite(), r.algorithm(), r.datasetSize(),
                    r.metrics().medianMillis(), r.metrics().minMillis(),
                    r.theoreticalTime(), r.theoreticalSpace(),
                    r.verified() ? "YES" : "NO"));
        }
        return sb.toString();
    }

    public static String toCsv(List<BenchmarkResult> results) {
        StringBuilder sb = new StringBuilder();
        sb.append("suite,algorithm,datasetSize,medianMs,minMs,theoreticalTime,theoreticalSpace,verified\n");
        for (BenchmarkResult r : results) {
            sb.append(String.format("%s,%s,%d,%.4f,%.4f,%s,%s,%s\n",
                    r.suite(), r.algorithm(), r.datasetSize(),
                    r.metrics().medianMillis(), r.metrics().minMillis(),
                    r.theoreticalTime(), r.theoreticalSpace(), r.verified()));
        }
        return sb.toString();
    }
}
