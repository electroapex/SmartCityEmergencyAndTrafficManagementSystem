package com.smartcity.cli.commands.benchmark;

import com.smartcity.cli.commands.GroupCommand;
import com.smartcity.cli.commands.PlannedCommand;
import com.smartcity.cli.commands.options.FormatOption;
import com.smartcity.cli.commands.options.PagingOptions;
import com.smartcity.cli.commands.options.SeedOption;
import com.smartcity.cli.validation.IdentifierConverter;
import com.smartcity.cli.validation.NonBlankStringConverter;
import com.smartcity.cli.validation.PositiveIntegerConverter;
import picocli.CommandLine.Command;
import picocli.CommandLine.Mixin;
import picocli.CommandLine.Option;

@Command(
        name = "benchmark",
        description = "Run and compare algorithm benchmarks.",
        footer = {
                "Examples:",
                "  smartcity benchmark run --algorithm dijkstra",
                "  smartcity benchmark compare --algorithms dijkstra,astar",
                "  smartcity benchmark report --format json"
        },
        subcommands = {
                BenchmarkCommand.Run.class,
                BenchmarkCommand.Compare.class,
                BenchmarkCommand.Report.class
        })
public final class BenchmarkCommand extends GroupCommand {

    @Command(
            name = "run",
            description = "Run a benchmark suite.",
            footer = {
                    "Examples:",
                    "  smartcity benchmark run --algorithm dijkstra",
                    "  smartcity benchmark run -a astar -s 5000 -i 10 --seed 42"
            })
    public static final class Run extends PlannedCommand {

        @Option(names = {"-a", "--algorithm"}, required = true, paramLabel = "NAME",
                converter = NonBlankStringConverter.class, description = "Algorithm name to benchmark.")
        private String algorithm;

        @Option(names = {"-s", "--size"}, paramLabel = "N", defaultValue = "1000",
                converter = PositiveIntegerConverter.class,
                description = "Input size (default: ${DEFAULT-VALUE}).")
        private int size;

        @Option(names = {"-i", "--iterations"}, paramLabel = "N", defaultValue = "5",
                converter = PositiveIntegerConverter.class,
                description = "Measured iterations (default: ${DEFAULT-VALUE}).")
        private int iterations;

        @Mixin
        private SeedOption seedOption;
    }

    @Command(
            name = "compare",
            description = "Compare benchmark results.",
            footer = {
                    "Examples:",
                    "  smartcity benchmark compare --algorithms dijkstra,astar",
                    "  smartcity benchmark compare -a dijkstra,astar -s 5000 -i 10"
            })
    public static final class Compare extends PlannedCommand {

        @Option(names = {"-a", "--algorithms"}, required = true, paramLabel = "LIST",
                converter = NonBlankStringConverter.class,
                description = "Comma-separated algorithm names.")
        private String algorithms;

        @Option(names = {"-s", "--size"}, paramLabel = "N", defaultValue = "1000",
                converter = PositiveIntegerConverter.class,
                description = "Input size (default: ${DEFAULT-VALUE}).")
        private int size;

        @Option(names = {"-i", "--iterations"}, paramLabel = "N", defaultValue = "5",
                converter = PositiveIntegerConverter.class,
                description = "Measured iterations (default: ${DEFAULT-VALUE}).")
        private int iterations;

        @Mixin
        private SeedOption seedOption;
    }

    @Command(
            name = "report",
            description = "Generate a benchmark report.",
            footer = {
                    "Examples:",
                    "  smartcity benchmark report",
                    "  smartcity benchmark report --run-id RUN-42 --format json --limit 10"
            })
    public static final class Report extends PlannedCommand {

        @Option(names = "--run-id", paramLabel = "ID", converter = IdentifierConverter.class,
                description = "Only include results from this benchmark run.")
        private String runId;

        @Mixin
        private FormatOption formatOption;

        @Mixin
        private PagingOptions paging;
    }
}
