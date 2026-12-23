package com.smartcity.cli.commands.system;

import com.smartcity.cli.ExitCodes;
import com.smartcity.cli.commands.BaseCommand;
import com.smartcity.cli.formatters.Output;
import com.smartcity.common.utilities.HumanReadable;
import com.smartcity.domain.enums.HealthStatus;
import com.smartcity.domain.models.HealthReport;
import com.smartcity.domain.models.SystemSnapshot;
import com.smartcity.services.HealthCheckService;
import com.smartcity.services.SystemInfoService;
import picocli.CommandLine.Command;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.Callable;

@Command(
        name = "status",
        description = "Show a concise operational status summary.",
        footer = {
                "Examples:",
                "  smartcity system status",
                "  smartcity system status --verbose"
        })
public final class SystemStatusCommand extends BaseCommand implements Callable<Integer> {

    private final SystemInfoService systemInfoService;
    private final HealthCheckService healthCheckService;
    private final Output output;

    public SystemStatusCommand(
            SystemInfoService systemInfoService,
            HealthCheckService healthCheckService,
            Output output) {
        this.systemInfoService = Objects.requireNonNull(systemInfoService, "systemInfoService");
        this.healthCheckService = Objects.requireNonNull(healthCheckService, "healthCheckService");
        this.output = Objects.requireNonNull(output, "output");
    }

    @Override
    public Integer call() {
        SystemSnapshot snapshot = systemInfoService.snapshot();
        HealthReport health = healthCheckService.check();
        HealthStatus overall = health.overallStatus();
        SystemSnapshot.StorageInfo storage = snapshot.storage();

        Map<String, String> values = new LinkedHashMap<>();
        values.put("Application Version", snapshot.application().version());
        values.put("Java Version", snapshot.runtime().javaVersion());
        values.put("Storage", storage.dataDirectory());
        values.put("Emergency Engine", "Not initialized");
        values.put("Hospital Engine", "Not initialized");

        if (output.verbose()) {
            values.put("Operating System", snapshot.operatingSystem().name()
                    + " " + snapshot.operatingSystem().version()
                    + " " + snapshot.operatingSystem().arch());
            values.put("Processors", Integer.toString(snapshot.operatingSystem().availableProcessors()));
            values.put("Configuration", storage.configFileLoaded()
                    ? storage.configFile()
                    : storage.configFile() + " (defaults in use)");
            values.put("Log Directory", storage.logDirectory());
            values.put("Working Directory", storage.workingDirectory());
            values.put("Health Checks", overall.name() + " (" + health.checks().size() + ")");
            values.put("Uptime", HumanReadable.duration(snapshot.uptimeMillis()));
            values.put("Captured At", snapshot.capturedAt());
        }

        output.heading("SmartCity Command Center");
        output.blankLine();
        output.println("System Status: " + renderStatus(overall));
        output.blankLine();
        output.keyValues(values);
        return ExitCodes.OK;
    }

    private String renderStatus(HealthStatus status) {
        return switch (status) {
            case UP -> output.style().green("OPERATIONAL");
            case DEGRADED -> output.style().yellow("DEGRADED");
            case DOWN -> output.style().red("DOWN");
        };
    }
}
