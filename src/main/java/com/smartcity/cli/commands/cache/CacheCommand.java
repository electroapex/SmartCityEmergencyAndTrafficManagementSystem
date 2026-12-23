package com.smartcity.cli.commands.cache;

import com.smartcity.cli.commands.GroupCommand;
import com.smartcity.cli.commands.PlannedCommand;
import com.smartcity.cli.commands.options.SeedOption;
import com.smartcity.cli.validation.NonBlankStringConverter;
import com.smartcity.cli.validation.PositiveIntegerConverter;
import picocli.CommandLine.Command;
import picocli.CommandLine.Mixin;
import picocli.CommandLine.Option;
import picocli.CommandLine.Parameters;

@Command(
        name = "cache",
        description = "Inspect and exercise the routing cache.",
        footer = {
                "Examples:",
                "  smartcity cache status --detailed",
                "  smartcity cache inspect ROUTE:NODE-01:NODE-09",
                "  smartcity cache simulate -r 5000 -c 256 --seed 42",
                "  smartcity cache clear --pattern \"ROUTE:*\" --force"
        },
        subcommands = {
                CacheCommand.Status.class,
                CacheCommand.Inspect.class,
                CacheCommand.Simulate.class,
                CacheCommand.Clear.class
        })
public final class CacheCommand extends GroupCommand {

    public enum EvictionPolicy {
        LRU,
        LFU,
        FIFO
    }

    @Command(
            name = "status",
            description = "Show cache configuration and hit statistics.",
            footer = {
                    "Examples:",
                    "  smartcity cache status",
                    "  smartcity cache status --detailed"
            })
    public static final class Status extends PlannedCommand {

        @Option(names = "--detailed", description = "Include per-policy and per-entry details.")
        private boolean detailed;
    }

    @Command(
            name = "inspect",
            description = "Inspect the contents of a cache entry.",
            footer = {
                    "Examples:",
                    "  smartcity cache inspect ROUTE:NODE-01:NODE-09",
                    "  smartcity cache inspect ROUTE:NODE-01:NODE-09 --raw"
            })
    public static final class Inspect extends PlannedCommand {

        @Parameters(index = "0", paramLabel = "KEY", converter = NonBlankStringConverter.class,
                description = "Cache key to inspect.")
        private String key;

        @Option(names = "--raw", description = "Show the raw stored value.")
        private boolean raw;
    }

    @Command(
            name = "simulate",
            description = "Simulate a workload against the cache.",
            footer = {
                    "Examples:",
                    "  smartcity cache simulate",
                    "  smartcity cache simulate -r 5000 -c 256 -p LFU --seed 42"
            })
    public static final class Simulate extends PlannedCommand {

        @Option(names = {"-r", "--requests"}, paramLabel = "N", defaultValue = "1000",
                converter = PositiveIntegerConverter.class,
                description = "Number of simulated requests (default: ${DEFAULT-VALUE}).")
        private int requests;

        @Option(names = {"-c", "--capacity"}, paramLabel = "N", defaultValue = "128",
                converter = PositiveIntegerConverter.class,
                description = "Maximum cache entries (default: ${DEFAULT-VALUE}).")
        private int capacity;

        @Option(names = {"-p", "--policy"}, paramLabel = "POLICY", defaultValue = "LRU",
                description = "Eviction policy: ${COMPLETION-CANDIDATES} (default: ${DEFAULT-VALUE}).")
        private EvictionPolicy policy;

        @Mixin
        private SeedOption seedOption;
    }

    @Command(
            name = "clear",
            description = "Clear cached entries.",
            footer = {
                    "Examples:",
                    "  smartcity cache clear --force",
                    "  smartcity cache clear --pattern \"ROUTE:*\" --force"
            })
    public static final class Clear extends PlannedCommand {

        @Option(names = {"-p", "--pattern"}, paramLabel = "GLOB",
                converter = NonBlankStringConverter.class,
                description = "Only clear keys matching this pattern.")
        private String pattern;

        @Option(names = "--force", description = "Skip the confirmation prompt.")
        private boolean force;
    }
}
