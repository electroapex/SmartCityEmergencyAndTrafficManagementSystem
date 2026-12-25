package com.smartcity.cli.commands.interactive;

import com.smartcity.analytics.BenchmarkEngine;
import com.smartcity.analytics.BenchmarkReportGenerator;
import com.smartcity.analytics.BenchmarkResult;
import com.smartcity.cli.formatters.TuiTheme;

import java.util.ArrayList;
import java.util.List;

/**
 * Performance Analytics &amp; Benchmark screens (Phase 14).
 */
public final class BenchmarkScreens {

    private static final BenchmarkEngine ENGINE = new BenchmarkEngine();
    private static final List<BenchmarkResult> HISTORY = new ArrayList<>();

    private BenchmarkScreens() {
    }

    public static TuiScreen menu(TuiContext context) {
        TuiTheme style = ScreenSupport.style(context);
        return new MenuScreen("Performance Benchmarks", List.of(
                MenuItem.of("Run All Benchmarks",
                        "Execute Traffic, Cache and Huffman benchmarks with warm-up runs",
                        () -> ScreenResult.push(runAndShow("All Benchmarks", ENGINE.runAll(), style))),
                MenuItem.of("Benchmark Traffic Algorithms",
                        "Compare GreedyTrafficOptimizer vs DynamicTrafficOptimizer",
                        () -> ScreenResult.push(runAndShow("Traffic Benchmarks",
                                ENGINE.benchmarkTraffic(10, 120), style))),
                MenuItem.of("Benchmark LRU Cache",
                        "Compare HospitalLRUCache vs uncached linear lookup",
                        () -> ScreenResult.push(runAndShow("LRU Cache Benchmarks",
                                ENGINE.benchmarkCache(500, 64), style))),
                MenuItem.of("Benchmark Huffman Coding",
                        "Measure Huffman encoding and decoding performance",
                        () -> ScreenResult.push(runAndShow("Huffman Benchmarks",
                                ENGINE.benchmarkHuffman(1000), style))),
                MenuItem.of("View Benchmark History",
                        "Inspect all benchmark results captured in this session",
                        () -> ScreenResult.push(resultsTable("Benchmark History", List.copyOf(HISTORY), style))),
                MenuItem.of("Export Markdown Report",
                        "Preview the Markdown table of captured benchmark results",
                        () -> ScreenResult.push(new InfoScreen(
                                "Benchmark Markdown Report",
                                () -> List.of(BenchmarkReportGenerator.toMarkdown(HISTORY).split("\n")),
                                ScreenResult::pop,
                                style))),
                MenuItem.of("Return to Dashboard",
                        "Return to the main dashboard",
                        ScreenResult::pop)
        ), ScreenResult::pop, style);
    }

    private static TuiScreen runAndShow(String title, List<BenchmarkResult> results, TuiTheme style) {
        HISTORY.addAll(results);
        return resultsTable(title, results, style);
    }

    private static TuiScreen resultsTable(String title, List<BenchmarkResult> results, TuiTheme style) {
        return new TableScreen<>(
                title,
                () -> results,
                List.of(
                        TableColumn.of("Suite", BenchmarkResult::suite),
                        TableColumn.of("Algorithm", BenchmarkResult::algorithm),
                        TableColumn.of("Size", r -> Integer.toString(r.datasetSize())),
                        TableColumn.of("Median", r -> String.format("%.3f ms", r.metrics().medianMillis())),
                        TableColumn.of("Min", r -> String.format("%.3f ms", r.metrics().minMillis())),
                        TableColumn.of("Time", BenchmarkResult::theoreticalTime)),
                result -> ScreenResult.push(new InfoScreen(
                        result.algorithm(),
                        () -> List.of(
                                "Suite:            " + result.suite(),
                                "Algorithm:        " + result.algorithm(),
                                "Dataset size:     " + result.datasetSize(),
                                "Median time:      " + String.format("%.4f ms", result.metrics().medianMillis()),
                                "Min time:         " + String.format("%.4f ms", result.metrics().minMillis()),
                                "Iterations:       " + result.metrics().iterations()
                                        + " (warm-ups: " + result.metrics().warmups() + ")",
                                "Theoretical time: " + result.theoreticalTime(),
                                "Theoretical space:" + result.theoreticalSpace(),
                                "Verified:         " + (result.verified() ? "YES" : "NO"),
                                "Notes:            " + result.notes()),
                        ScreenResult::pop,
                        style)),
                ScreenResult::pop,
                style);
    }
}
