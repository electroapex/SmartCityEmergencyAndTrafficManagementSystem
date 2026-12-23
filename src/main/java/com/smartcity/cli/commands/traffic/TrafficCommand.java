package com.smartcity.cli.commands.traffic;

import com.smartcity.cli.commands.GroupCommand;
import com.smartcity.cli.commands.PlannedCommand;
import com.smartcity.cli.commands.options.FormatOption;
import com.smartcity.cli.validation.PositiveIntegerConverter;
import com.smartcity.domain.enums.CityArea;
import picocli.CommandLine.Command;
import picocli.CommandLine.Mixin;
import picocli.CommandLine.Option;
import picocli.CommandLine.ParameterException;

@Command(
        name = "traffic",
        description = "Inspect and optimize traffic flow.",
        footer = {
                "Examples:",
                "  smartcity traffic status --area GULBERG",
                "  smartcity traffic optimize --strategy ADAPTIVE",
                "  smartcity traffic compare --strategy-a GREEDY --strategy-b ADAPTIVE"
        },
        subcommands = {
                TrafficCommand.Status.class,
                TrafficCommand.Optimize.class,
                TrafficCommand.Compare.class
        })
public final class TrafficCommand extends GroupCommand {

    public enum Strategy {
        GREEDY,
        BALANCED,
        ADAPTIVE
    }

    @Command(
            name = "status",
            description = "Show current traffic conditions.",
            footer = {
                    "Examples:",
                    "  smartcity traffic status",
                    "  smartcity traffic status --area GULBERG --format json"
            })
    public static final class Status extends PlannedCommand {

        @Option(names = {"-a", "--area"}, paramLabel = "AREA",
                description = "Restrict to a city area: ${COMPLETION-CANDIDATES}.")
        private CityArea area;

        @Mixin
        private FormatOption formatOption;
    }

    @Command(
            name = "optimize",
            description = "Optimize signal timing for current conditions.",
            footer = {
                    "Examples:",
                    "  smartcity traffic optimize",
                    "  smartcity traffic optimize -a JOHAR_TOWN -s ADAPTIVE -i 250"
            })
    public static final class Optimize extends PlannedCommand {

        @Option(names = {"-a", "--area"}, paramLabel = "AREA",
                description = "Restrict to a city area: ${COMPLETION-CANDIDATES}.")
        private CityArea area;

        @Option(names = {"-s", "--strategy"}, paramLabel = "STRATEGY", defaultValue = "BALANCED",
                description = "Optimization strategy: ${COMPLETION-CANDIDATES} (default: ${DEFAULT-VALUE}).")
        private Strategy strategy;

        @Option(names = {"-i", "--iterations"}, paramLabel = "N", defaultValue = "100",
                converter = PositiveIntegerConverter.class,
                description = "Optimization iterations (default: ${DEFAULT-VALUE}).")
        private int iterations;
    }

    @Command(
            name = "compare",
            description = "Compare traffic strategies or scenarios.",
            footer = {
                    "Examples:",
                    "  smartcity traffic compare --strategy-a GREEDY --strategy-b ADAPTIVE",
                    "  smartcity traffic compare --strategy-a BALANCED --strategy-b ADAPTIVE"
            })
    public static final class Compare extends PlannedCommand {

        @Option(names = {"-a", "--area"}, paramLabel = "AREA",
                description = "Restrict to a city area: ${COMPLETION-CANDIDATES}.")
        private CityArea area;

        @Option(names = "--strategy-a", required = true, paramLabel = "STRATEGY",
                description = "First strategy: ${COMPLETION-CANDIDATES}.")
        private Strategy strategyA;

        @Option(names = "--strategy-b", required = true, paramLabel = "STRATEGY",
                description = "Second strategy: ${COMPLETION-CANDIDATES}.")
        private Strategy strategyB;

        @Override
        public Integer call() {
            if (strategyA == strategyB) {
                throw new ParameterException(spec.commandLine(),
                        "--strategy-a and --strategy-b must be different");
            }
            return unavailable();
        }
    }
}
