package com.smartcity.cli.commands.system;

import com.smartcity.cli.ExitCodes;
import com.smartcity.cli.commands.BaseCommand;
import com.smartcity.cli.commands.options.FormatOption;
import com.smartcity.cli.formatters.JsonFormatter;
import com.smartcity.cli.formatters.Output;
import com.smartcity.cli.formatters.OutputFormat;
import com.smartcity.cli.formatters.Table;
import com.smartcity.cli.validation.PositiveIntegerConverter;
import com.smartcity.domain.enums.HealthStatus;
import com.smartcity.domain.models.HealthCheckResult;
import com.smartcity.domain.models.HealthReport;
import com.smartcity.services.HealthCheckService;
import picocli.CommandLine.Command;
import picocli.CommandLine.Mixin;
import picocli.CommandLine.Option;

import java.util.Objects;
import java.util.concurrent.Callable;

@Command(
        name = "health",
        description = "Run runtime, storage, configuration and disk-space health checks.",
        footer = {
                "Examples:",
                "  smartcity system health",
                "  smartcity system health --min-free-space 500",
                "  smartcity system health --format json"
        })
public final class SystemHealthCommand extends BaseCommand implements Callable<Integer> {

    @Option(
            names = "--min-free-space",
            paramLabel = "MB",
            defaultValue = "100",
            converter = PositiveIntegerConverter.class,
            description = "Minimum free disk space in MB for the data volume (default: ${DEFAULT-VALUE}).")
    private int minimumFreeSpaceMb;

    @Mixin
    private FormatOption formatOption;

    private final HealthCheckService healthCheckService;
    private final JsonFormatter jsonFormatter;
    private final Output output;

    public SystemHealthCommand(
            HealthCheckService healthCheckService,
            JsonFormatter jsonFormatter,
            Output output) {
        this.healthCheckService = Objects.requireNonNull(healthCheckService, "healthCheckService");
        this.jsonFormatter = Objects.requireNonNull(jsonFormatter, "jsonFormatter");
        this.output = Objects.requireNonNull(output, "output");
    }

    @Override
    public Integer call() {
        HealthReport report = healthCheckService.check(minimumFreeSpaceMb);
        HealthStatus overall = report.overallStatus();
        int exitCode = overall.isHealthy() ? ExitCodes.OK : ExitCodes.UNHEALTHY;

        if (formatOption.format() == OutputFormat.JSON) {
            output.println(jsonFormatter.format(report));
            return exitCode;
        }

        output.heading("System health");
        Table.Builder table = Table.builder("Check", "Status", "Details");
        for (HealthCheckResult check : report.checks()) {
            table.row(check.name(), renderStatus(check.status()), check.message());
        }
        output.table(table.build());
        output.blankLine();

        switch (overall) {
            case UP -> output.success("All " + report.checks().size() + " health checks passed.");
            case DEGRADED -> output.warning(
                    overall + ": " + report.count(HealthStatus.DEGRADED) + " check(s) degraded.");
            case DOWN -> output.error(
                    overall + ": " + report.count(HealthStatus.DOWN) + " check(s) failed.");
        }
        return exitCode;
    }

    private String renderStatus(HealthStatus status) {
        return switch (status) {
            case UP -> output.style().green("UP");
            case DEGRADED -> output.style().yellow("DEGRADED");
            case DOWN -> output.style().red("DOWN");
        };
    }
}
