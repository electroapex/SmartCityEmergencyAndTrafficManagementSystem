package com.smartcity.cli.commands.system;

import com.smartcity.cli.commands.GroupCommand;
import picocli.CommandLine.Command;

@Command(
        name = "system",
        description = "Inspect the SmartCity runtime, build and health.",
        footer = {
                "Examples:",
                "  smartcity system status",
                "  smartcity system info --format json",
                "  smartcity system health --min-free-space 500"
        },
        subcommands = {
                SystemStatusCommand.class,
                SystemInfoCommand.class,
                SystemHealthCommand.class
        })
public final class SystemCommand extends GroupCommand {
}
