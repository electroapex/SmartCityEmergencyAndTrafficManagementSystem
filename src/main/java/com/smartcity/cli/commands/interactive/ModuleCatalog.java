package com.smartcity.cli.commands.interactive;

import com.smartcity.cli.formatters.TuiTheme;

import java.util.List;

/**
 * Dashboard entries and their target screens.
 */
public final class ModuleCatalog {

    private ModuleCatalog() {
    }

    public static List<MenuItem> items(TuiContext context) {
        TuiTheme style = ScreenSupport.style(context);
        return List.of(
                MenuItem.of("Emergency Management", "Emergency calls, min-heap dispatch, cancel and history",
                        () -> ScreenResult.push(EmergencyScreens.menu(context))),
                MenuItem.of("Hospital Management", "Hospitals, patients, beds and AVL tree inspection",
                        () -> ScreenResult.push(HospitalScreens.menu(context))),
                MenuItem.of("Road Network Management", "12 areas, closures, BFS/DFS and ambulance rerouting",
                        () -> ScreenResult.push(RoadScreens.menu(context))),
                MenuItem.of("Route Optimization", "Routes, active journeys and closure simulation",
                        () -> ScreenResult.push(RouteScreens.menu(context))),
                MenuItem.of("Communication & Compression", "Huffman encoding, decoding, tree and history",
                        () -> ScreenResult.push(HuffmanScreens.menu(context))),
                MenuItem.of("Traffic Management", "Signals, phases and green timing",
                        () -> ScreenResult.push(TrafficScreens.menu(context))),
                MenuItem.of("LRU Cache Management", "LRU cache metadata and workload simulation",
                        () -> ScreenResult.push(PlannedScreens.info(
                                "LRU Cache Management",
                                "Exercise the hospital LRU cache built from a custom HashMap and doubly linked list.",
                                List.of(
                                        "Inspect cache entries and hit/miss statistics",
                                        "Simulate request sequences",
                                        "Clear or resize the cache"),
                                "cache",
                                style))),
                MenuItem.of("Algorithm Operations", "Heaps, AVL trees and graph text views",
                        () -> ScreenResult.push(PlannedScreens.info(
                                "Algorithm Operations",
                                "Explore the project's data structures interactively.",
                                List.of(
                                        "Binary min-heap operations",
                                        "AVL tree insert, delete and traversal",
                                        "Graph construction and traversal",
                                        "Text visualization of structures"),
                                "algorithms",
                                style))),
                MenuItem.of("Performance Benchmarks", "Real algorithm benchmarks and comparisons",
                        () -> ScreenResult.push(PlannedScreens.info(
                                "Performance Benchmarks",
                                "Measure real algorithm runs and compare results.",
                                List.of(
                                        "Run a benchmark suite",
                                        "Compare algorithms on the same input",
                                        "Generate a benchmark report"),
                                "benchmark",
                                style))),
                MenuItem.of("Data Management", "Validated backups, restore and JSON export",
                        () -> ScreenResult.push(DataScreens.menu(context))),
                MenuItem.of("System Settings", "Runtime status, health, paths and version",
                        () -> ScreenResult.push(SystemScreens.menu(context))),
                MenuItem.of("Exit Application", "Leave the command center", ScreenResult::exit)
        );
    }
}
