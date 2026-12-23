package com.smartcity.cli.commands.interactive;

import com.smartcity.cli.formatters.TuiTheme;
import com.smartcity.common.utilities.AppVersion;
import com.smartcity.domain.models.HealthCheckResult;
import com.smartcity.domain.models.HealthReport;
import com.smartcity.domain.models.SystemSnapshot;

import java.util.ArrayList;
import java.util.List;

/**
 * System Settings screens.
 */
public final class SystemScreens {

    private SystemScreens() {
    }

    public static TuiScreen menu(TuiContext context) {
        TuiTheme style = ScreenSupport.style(context);
        return new MenuScreen("System Settings", List.of(
                MenuItem.of("Application Status", "Show application version, Java runtime, OS and uptime",
                        () -> ScreenResult.push(statusScreen(context, style))),
                MenuItem.of("Run Health Check", "Run probes for storage, config file, permissions and disk space",
                        () -> ScreenResult.push(healthScreen(context, style))),
                MenuItem.of("Storage & Configuration", "Show configured data, backup, log and config locations",
                        () -> ScreenResult.push(configurationScreen(context, style))),
                MenuItem.of("About SmartCity", "Show project stack and version details",
                        () -> ScreenResult.push(aboutScreen(style))),
                MenuItem.of("Back to Dashboard", "Return to the dashboard", ScreenResult::pop)
        ), ScreenResult::pop, style);
    }

    private static TuiScreen statusScreen(TuiContext context, TuiTheme style) {
        return new InfoScreen("Application Status", () -> {
            SystemSnapshot snapshot = context.systemInfo().snapshot();
            return List.of(
                    "Application:     " + snapshot.application().name(),
                    "Version:         " + snapshot.application().version(),
                    "Java:            " + snapshot.runtime().javaVersion()
                            + " (" + snapshot.runtime().javaVendor() + ")",
                    "JVM:             " + snapshot.runtime().jvmName(),
                    "Operating system: " + snapshot.operatingSystem().name()
                            + " " + snapshot.operatingSystem().version(),
                    "Architecture:    " + snapshot.operatingSystem().arch(),
                    "Processors:      " + snapshot.operatingSystem().availableProcessors(),
                    "Uptime:          " + snapshot.uptimeMillis() + " ms",
                    "Captured:        " + snapshot.capturedAt());
        }, ScreenResult::pop, style);
    }

    private static TuiScreen healthScreen(TuiContext context, TuiTheme style) {
        return new InfoScreen("Health Check", () -> {
            HealthReport report = context.health().check();
            List<String> lines = new ArrayList<>();
            lines.add("Overall: " + report.overallStatus());
            lines.add("Checked: " + report.checkedAt());
            lines.add("");
            for (HealthCheckResult check : report.checks()) {
                lines.add("[" + check.status() + "] " + check.name());
                lines.add("    " + check.message());
            }
            return lines;
        }, ScreenResult::pop, style);
    }

    private static TuiScreen configurationScreen(TuiContext context, TuiTheme style) {
        return new InfoScreen("Storage & Configuration", () -> List.of(
                "Data directory:     " + context.config().dataDirectory(),
                "Backup directory:   " + context.config().backupDirectory(),
                "Log directory:      " + context.config().logDirectory(),
                "Configuration file: " + context.config().configDescription(),
                "Color mode:         " + context.config().colorMode(),
                "Log level:          " + context.config().logLevel(),
                "",
                "Override the storage root with SMARTCITY_DATA_DIR or the",
                "'dataDirectory' key in the JSON configuration file."),
                ScreenResult::pop,
                style);
    }

    private static TuiScreen aboutScreen(TuiTheme style) {
        return new InfoScreen("About SmartCity", () -> List.of(
                AppVersion.APPLICATION_NAME + " " + AppVersion.version(),
                "Smart City Emergency & Traffic Management System",
                "",
                "A Data Structures and Algorithms project built as a",
                "professional Java terminal application.",
                "",
                "Stack: Java 21, Maven, Picocli, Jackson, JLine,",
                "SLF4J/Logback and JUnit 5.",
                "",
                "The direct command-line interface remains available",
                "alongside this interactive console."),
                ScreenResult::pop,
                style);
    }
}
