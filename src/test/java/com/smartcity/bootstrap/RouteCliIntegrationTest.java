package com.smartcity.bootstrap;

import com.smartcity.cli.formatters.Output;
import com.smartcity.config.ApplicationConfig;
import com.smartcity.config.ColorMode;
import com.smartcity.config.LogLevel;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.PrintWriter;
import java.io.StringWriter;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class RouteCliIntegrationTest {

    @TempDir
    Path tempDirectory;

    @BeforeEach
    void seedRoads() {
        run("road", "add", "--from", "GULBERG", "--to", "MODEL_TOWN", "-d", "5.2", "-t", "14");
        run("road", "add", "--from", "MODEL_TOWN", "--to", "JOHAR_TOWN", "-d", "4.5", "-t", "12");
    }

    @Test
    void dijkstraAstarAndCompareCommandsUseThePersistedGraph() {
        RunResult dijkstra = run("route", "dijkstra", "--from", "GULBERG",
                "--to", "JOHAR_TOWN", "--show-path");
        assertEquals(0, dijkstra.exitCode(), dijkstra.standardError());
        assertTrue(dijkstra.standardOutput().contains("9.70 km"));
        assertTrue(dijkstra.standardOutput().contains("26 min"));
        assertTrue(dijkstra.standardOutput().contains("Gulberg"));
        assertTrue(dijkstra.standardOutput().contains("Johar Town"));

        RunResult astar = run("route", "astar", "--from", "GULBERG",
                "--to", "JOHAR_TOWN", "--objective", "LOWEST_TRAVEL_TIME");
        assertEquals(0, astar.exitCode(), astar.standardError());
        assertTrue(astar.standardOutput().contains("26 min"));

        RunResult compare = run("route", "compare", "--from", "GULBERG", "--to", "JOHAR_TOWN");
        assertEquals(0, compare.exitCode(), compare.standardError());
        assertTrue(compare.standardOutput().contains("Optimal costs agree:"));
        assertTrue(compare.standardOutput().contains("YES"));
        assertTrue(compare.standardOutput().contains("A* is not guaranteed to be faster"));
    }

    @Test
    void closedRoadsAreExcludedFromRouteCommands() {
        run("road", "close", "R-001", "--reason", "Construction");
        RunResult result = run("route", "dijkstra", "--from", "GULBERG", "--to", "JOHAR_TOWN");
        assertEquals(0, result.exitCode(), result.standardError());
        assertTrue(result.standardError().contains("No active route"));
    }

    @Test
    void invalidAreaAndSameAreaAreUsageErrors() {
        RunResult same = run("route", "dijkstra", "--from", "GULBERG", "--to", "gulberg");
        assertEquals(2, same.exitCode());
        assertTrue(same.standardError().contains("must be different"));

        RunResult unknown = run("route", "astar", "--from", "GULBERG", "--to", "UNKNOWN_AREA");
        assertEquals(2, unknown.exitCode());
        assertTrue(unknown.standardError().contains("not a registered Lahore area"));
    }

    private RunResult run(String... args) {
        ApplicationConfig config = new ApplicationConfig(
                "SmartCity Command Center", "test-version",
                tempDirectory.resolve("config.json"), false,
                tempDirectory.resolve("data"),
                tempDirectory.resolve("backups"),
                tempDirectory.resolve("logs"),
                ColorMode.NEVER, LogLevel.WARN);
        StringWriter out = new StringWriter();
        StringWriter err = new StringWriter();
        Output output = new Output(new PrintWriter(out, true), new PrintWriter(err, true), false);
        try (ApplicationBootstrap bootstrap = new ApplicationBootstrap(config, output)) {
            int code = bootstrap.run(args);
            return new RunResult(code, out.toString(), err.toString());
        }
    }

    private record RunResult(int exitCode, String standardOutput, String standardError) {
    }
}
