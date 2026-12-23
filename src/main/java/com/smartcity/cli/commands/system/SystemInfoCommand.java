package com.smartcity.cli.commands.system;

import com.smartcity.cli.ExitCodes;
import com.smartcity.cli.commands.BaseCommand;
import com.smartcity.cli.commands.options.FormatOption;
import com.smartcity.cli.formatters.JsonFormatter;
import com.smartcity.cli.formatters.Output;
import com.smartcity.cli.formatters.OutputFormat;
import com.smartcity.cli.formatters.Table;
import com.smartcity.common.utilities.HumanReadable;
import com.smartcity.domain.models.SystemSnapshot;
import com.smartcity.services.SystemInfoService;
import picocli.CommandLine.Command;
import picocli.CommandLine.Mixin;

import java.lang.management.ManagementFactory;
import java.util.Objects;
import java.util.concurrent.Callable;

@Command(
        name = "info",
        description = "Show detailed build, runtime, memory and storage information.",
        footer = {
                "Examples:",
                "  smartcity system info",
                "  smartcity system info --format json",
                "  smartcity system info --verbose"
        })
public final class SystemInfoCommand extends BaseCommand implements Callable<Integer> {

    @Mixin
    private FormatOption formatOption;

    private final SystemInfoService systemInfoService;
    private final JsonFormatter jsonFormatter;
    private final Output output;

    public SystemInfoCommand(
            SystemInfoService systemInfoService,
            JsonFormatter jsonFormatter,
            Output output) {
        this.systemInfoService = Objects.requireNonNull(systemInfoService, "systemInfoService");
        this.jsonFormatter = Objects.requireNonNull(jsonFormatter, "jsonFormatter");
        this.output = Objects.requireNonNull(output, "output");
    }

    @Override
    public Integer call() {
        SystemSnapshot snapshot = systemInfoService.snapshot();
        if (formatOption.format() == OutputFormat.JSON) {
            output.println(jsonFormatter.format(snapshot));
            return ExitCodes.OK;
        }
        render(snapshot);
        return ExitCodes.OK;
    }

    private void render(SystemSnapshot snapshot) {
        SystemSnapshot.ApplicationInfo application = snapshot.application();
        SystemSnapshot.RuntimeInfo runtime = snapshot.runtime();
        SystemSnapshot.OperatingSystemInfo operatingSystem = snapshot.operatingSystem();
        SystemSnapshot.MemoryInfo memory = snapshot.memory();
        SystemSnapshot.StorageInfo storage = snapshot.storage();

        section("Application", Table.builder("Property", "Value")
                .row("Name", application.name())
                .row("Version", application.version())
                .row("Color mode", application.colorMode())
                .row("Log level", application.logLevel())
                .row("Uptime", HumanReadable.duration(snapshot.uptimeMillis()))
                .row("Captured at", snapshot.capturedAt())
                .build());

        section("Runtime", Table.builder("Property", "Value")
                .row("Java version", runtime.javaVersion())
                .row("Java vendor", runtime.javaVendor())
                .row("JVM", runtime.jvmName())
                .row("JVM version", runtime.jvmVersion())
                .build());

        section("Operating system", Table.builder("Property", "Value")
                .row("Name", operatingSystem.name())
                .row("Version", operatingSystem.version())
                .row("Architecture", operatingSystem.arch())
                .row("Available processors", Integer.toString(operatingSystem.availableProcessors()))
                .build());

        section("Memory", Table.builder("Property", "Value")
                .row("Heap used", HumanReadable.bytes(memory.heapUsedBytes()))
                .row("Heap committed", HumanReadable.bytes(memory.heapCommittedBytes()))
                .row("Heap maximum", HumanReadable.bytes(memory.heapMaxBytes()))
                .row("Non-heap used", HumanReadable.bytes(memory.nonHeapUsedBytes()))
                .build());

        section("Storage", Table.builder("Property", "Value")
                .row("Working directory", storage.workingDirectory())
                .row("Data directory", storage.dataDirectory())
                .row("Backup directory", storage.backupDirectory())
                .row("Log directory", storage.logDirectory())
                .row("Configuration file", storage.configFile())
                .row("Configuration loaded", storage.configFileLoaded() ? "yes" : "no (defaults in use)")
                .build());

        if (output.verbose()) {
            section("Diagnostics", Table.builder("Property", "Value")
                    .row("Process ID", Long.toString(ProcessHandle.current().pid()))
                    .row("JVM arguments", jvmArguments())
                    .row("Configuration source", storage.configFileLoaded() ? "file" : "built-in defaults")
                    .build());
        }
    }

    private String jvmArguments() {
        var arguments = ManagementFactory.getRuntimeMXBean().getInputArguments();
        return arguments.isEmpty() ? "(none)" : String.join(" ", arguments);
    }

    private void section(String title, Table table) {
        output.heading(title);
        output.table(table);
        output.blankLine();
    }
}
