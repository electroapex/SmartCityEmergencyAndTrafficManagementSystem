package com.smartcity.bootstrap;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.smartcity.cli.formatters.Output;
import com.smartcity.config.ApplicationConfig;
import com.smartcity.config.ColorMode;
import com.smartcity.config.LogLevel;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.PrintWriter;
import java.io.StringWriter;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ApplicationBootstrapTest {

    @TempDir
    Path tempDirectory;

    private record RunResult(int exitCode, String standardOutput, String standardError) {
    }

    private RunResult run(String... args) {
        return run(false, args);
    }

    private RunResult run(boolean colorEnabled, String... args) {
        ApplicationConfig config = new ApplicationConfig(
                "SmartCity Command Center",
                "test-version",
                tempDirectory.resolve("config.json"),
                false,
                tempDirectory.resolve("data"),
                tempDirectory.resolve("backups"),
                tempDirectory.resolve("logs"),
                ColorMode.NEVER,
                LogLevel.WARN);

        StringWriter out = new StringWriter();
        StringWriter err = new StringWriter();
        Output output = new Output(new PrintWriter(out, true), new PrintWriter(err, true), colorEnabled);

        try (ApplicationBootstrap bootstrap = new ApplicationBootstrap(config, output)) {
            int exitCode = bootstrap.run(args);
            return new RunResult(exitCode, out.toString(), err.toString());
        }
    }

    @Test
    void helpListsEveryTopLevelCommandGroup() {
        RunResult result = run("--help");

        assertEquals(0, result.exitCode());
        for (String group : List.of(
                "system", "emergency", "hospital", "road", "route", "communication",
                "traffic", "cache", "algorithms", "benchmark", "data")) {
            assertTrue(result.standardOutput().contains(group), () -> "missing command group: " + group);
        }
    }

    @Test
    void versionUsesTheBuildVersionProvider() {
        RunResult result = run("--version");

        assertEquals(0, result.exitCode());
        assertTrue(result.standardOutput().contains("SmartCity Command Center"));
        assertTrue(result.standardOutput().contains("Java "));
    }

    @Test
    void nestedHelpIsAvailableThroughInheritedOptions() {
        RunResult result = run("emergency", "add", "--help");

        assertEquals(0, result.exitCode());
        assertTrue(result.standardOutput().contains("Usage: smartcity emergency add"));
    }

    @Test
    void unknownCommandIsAUsageError() {
        RunResult result = run("not-a-command");

        assertEquals(2, result.exitCode());
        assertTrue(result.standardError().contains("not-a-command"));
        assertTrue(result.standardError().contains("Usage: smartcity"));
    }

    @Test
    void systemStatusRuns() {
        RunResult result = run("system", "status");

        assertEquals(0, result.exitCode());
        assertTrue(result.standardOutput().contains("System Status:"));
        assertTrue(result.standardOutput().contains("Storage"));
        assertTrue(result.standardOutput().contains("Emergency Engine"));
    }

    @Test
    void systemInfoJsonIsValidAndStructured() throws Exception {
        RunResult result = run("system", "info", "--format", "json");

        assertEquals(0, result.exitCode());
        JsonNode json = new ObjectMapper().readTree(result.standardOutput());
        assertEquals("SmartCity Command Center", json.path("application").path("name").asText());
        assertEquals("test-version", json.path("application").path("version").asText());
        assertFalse(json.path("runtime").path("javaVersion").asText().isBlank());
        assertTrue(json.path("storage").path("dataDirectory").asText().endsWith("data"));
    }

    @Test
    void systemHealthSucceedsForWritableTemporaryDirectories() {
        RunResult result = run("system", "health");

        assertEquals(0, result.exitCode());
        assertTrue(result.standardOutput().contains("Java runtime"));
        assertTrue(result.standardOutput().contains("All 6 health checks passed."));
    }

    @Test
    void plannedCommandExplainsThatItIsNotImplemented() {
        RunResult result = run(
                "emergency", "add", "--type", "MEDICAL", "--location", "Main Street 12");

        assertEquals(3, result.exitCode());
        assertTrue(result.standardError().contains("not available in the current development phase"));
    }

    @Test
    void groupWithoutSubcommandPrintsGroupHelp() {
        RunResult result = run("hospital");

        assertEquals(0, result.exitCode());
        assertTrue(result.standardOutput().contains("Usage: smartcity hospital"));
        assertTrue(result.standardOutput().contains("beds"));
    }

    @Test
    void invalidEnumValueIsAUsageError() {
        RunResult result = run("system", "info", "--format", "yaml");

        assertEquals(2, result.exitCode());
        assertTrue(result.standardError().contains("yaml"));
    }

    @Test
    void healthRejectsNonPositiveMinimumFreeSpace() {
        RunResult result = run("system", "health", "--min-free-space", "0");

        assertEquals(2, result.exitCode());
        assertTrue(result.standardError().contains("greater than zero"));
    }

    @Test
    void rootHelpShowsApplicationIdentityAndGlobalOptions() {
        RunResult result = run("--help");

        assertEquals(0, result.exitCode());
        assertTrue(result.standardOutput().contains("SmartCity Command Center"));
        assertTrue(result.standardOutput().contains("Smart City Emergency & Traffic Management System"));
        assertTrue(result.standardOutput().contains("--verbose"));
        assertTrue(result.standardOutput().contains("--no-color"));
    }

    @Test
    void leafHelpShowsOptionsAndExamples() {
        RunResult result = run("emergency", "add", "--help");

        assertEquals(0, result.exitCode());
        assertTrue(result.standardOutput().contains("--type"));
        assertTrue(result.standardOutput().contains("Examples:"));
    }

    @Test
    void verboseFlagPrintsExecutionSummary() {
        RunResult result = run("--verbose", "system", "status");

        assertEquals(0, result.exitCode());
        assertTrue(result.standardError().contains("Execution summary"));
        assertTrue(result.standardError().contains("system status"));
        assertTrue(result.standardError().contains("SUCCESS"));
        assertFalse(result.standardOutput().contains("Execution summary"));
    }

    @Test
    void verboseFlagIsInheritedAfterSubcommand() {
        RunResult result = run("system", "status", "--verbose");

        assertEquals(0, result.exitCode());
        assertTrue(result.standardError().contains("Execution summary"));
    }

    @Test
    void verboseJsonOutputStaysMachineReadable() throws Exception {
        RunResult result = run("--verbose", "system", "info", "--format", "json");

        assertEquals(0, result.exitCode());
        new ObjectMapper().readTree(result.standardOutput());
        assertTrue(result.standardError().contains("Execution summary"));
    }

    @Test
    void verboseHelpDoesNotPrintAnExecutionSummary() {
        RunResult result = run("--verbose", "--help");

        assertEquals(0, result.exitCode());
        assertFalse(result.standardError().contains("Execution summary"));
    }

    @Test
    void noColorOverridesAnEnabledColorOutput() {
        RunResult colored = run(true, "system", "status");
        RunResult plain = run(true, "--no-color", "system", "status");

        assertTrue(colored.standardOutput().contains("\u001B["));
        assertFalse(plain.standardOutput().contains("\u001B["));
    }

    @Test
    void missingRequiredOptionIsAUsageError() {
        RunResult result = run("emergency", "add");

        assertEquals(2, result.exitCode());
        assertTrue(result.standardError().contains("--type"));
        assertTrue(result.standardError().contains("Missing required option"));
    }

    @Test
    void invalidIdentifierIsAUsageError() {
        RunResult result = run("emergency", "dispatch", "not a valid id!");

        assertEquals(2, result.exitCode());
        assertTrue(result.standardError().contains("letters, digits"));
    }

    @Test
    void blankRequiredStringIsAUsageError() {
        RunResult result = run("emergency", "add", "--type", "MEDICAL", "--location", "   ");

        assertEquals(2, result.exitCode());
        assertTrue(result.standardError().contains("must not be blank"));
    }

    @Test
    void invalidEnumValueIsAUsageErrorForPlannedCommands() {
        RunResult result = run(
                "emergency", "add", "--type", "BANANA", "--location", "Main Street");

        assertEquals(2, result.exitCode());
        assertTrue(result.standardError().contains("BANANA"));
    }

    @Test
    void negativeNumericOptionIsAUsageError() {
        RunResult result = run("algorithms", "graph", "--nodes", "5", "--edges=-1");

        assertEquals(2, result.exitCode());
        assertTrue(result.standardError().contains("zero or greater"));
    }

    @Test
    void crossFieldValidationRunsBeforeTheUnavailableMessage() {
        RunResult result = run("route", "dijkstra", "--from", "NODE-01", "--to", "node-01");

        assertEquals(2, result.exitCode());
        assertTrue(result.standardError().contains("must be different"));
    }

    @Test
    void fullyValidatedPlannedCommandStillExitsThree() {
        RunResult result = run(
                "hospital", "add", "--name", "City General", "--area", "GULBERG", "--beds", "120");

        assertEquals(3, result.exitCode());
        assertTrue(result.standardError().contains("not available in the current development phase"));
    }

    @Test
    void enumNamesRemainCaseInsensitiveAfterDomainChanges() {
        RunResult result = run(
                "emergency", "add", "-t", "medical", "-l", "Main St 12", "-p", "serious");

        assertEquals(3, result.exitCode());
    }

    @Test
    void healthJsonIsValidAndContainsChecks() throws Exception {
        RunResult result = run("system", "health", "--format", "json");

        assertEquals(0, result.exitCode());
        JsonNode json = new ObjectMapper().readTree(result.standardOutput());
        assertTrue(json.path("checks").isArray());
        assertTrue(json.path("checks").size() > 0);
    }
}
