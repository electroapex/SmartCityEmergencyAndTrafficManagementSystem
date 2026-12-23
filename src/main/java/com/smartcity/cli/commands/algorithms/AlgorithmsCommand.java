package com.smartcity.cli.commands.algorithms;

import com.smartcity.cli.commands.GroupCommand;
import com.smartcity.cli.commands.PlannedCommand;
import com.smartcity.cli.commands.options.SeedOption;
import com.smartcity.cli.validation.NonNegativeIntegerConverter;
import com.smartcity.cli.validation.PositiveIntegerConverter;
import picocli.CommandLine.Command;
import picocli.CommandLine.Mixin;
import picocli.CommandLine.Option;
import picocli.CommandLine.ParameterException;

@Command(
        name = "algorithms",
        description = "Explore data-structure algorithms and visualizations.",
        footer = {
                "Examples:",
                "  smartcity algorithms heap --size 32",
                "  smartcity algorithms avl --size 64 --seed 7",
                "  smartcity algorithms graph --nodes 20 --edges 40",
                "  smartcity algorithms visualize --structure HEAP"
        },
        subcommands = {
                AlgorithmsCommand.Heap.class,
                AlgorithmsCommand.Avl.class,
                AlgorithmsCommand.Graph.class,
                AlgorithmsCommand.Visualize.class
        })
public final class AlgorithmsCommand extends GroupCommand {

    public enum Structure {
        HEAP,
        AVL,
        GRAPH
    }

    @Command(
            name = "heap",
            description = "Run binary-heap operations.",
            footer = {
                    "Examples:",
                    "  smartcity algorithms heap",
                    "  smartcity algorithms heap --size 32 --seed 7"
            })
    public static final class Heap extends PlannedCommand {

        @Option(names = {"-s", "--size"}, paramLabel = "N", defaultValue = "16",
                converter = PositiveIntegerConverter.class,
                description = "Number of elements (default: ${DEFAULT-VALUE}).")
        private int size;

        @Mixin
        private SeedOption seedOption;
    }

    @Command(
            name = "avl",
            description = "Run AVL-tree operations.",
            footer = {
                    "Examples:",
                    "  smartcity algorithms avl",
                    "  smartcity algorithms avl --size 64 --seed 11"
            })
    public static final class Avl extends PlannedCommand {

        @Option(names = {"-s", "--size"}, paramLabel = "N", defaultValue = "16",
                converter = PositiveIntegerConverter.class,
                description = "Number of elements (default: ${DEFAULT-VALUE}).")
        private int size;

        @Mixin
        private SeedOption seedOption;
    }

    @Command(
            name = "graph",
            description = "Run graph algorithms.",
            footer = {
                    "Examples:",
                    "  smartcity algorithms graph",
                    "  smartcity algorithms graph --nodes 20 --edges 40 --seed 3"
            })
    public static final class Graph extends PlannedCommand {

        @Option(names = {"-n", "--nodes"}, paramLabel = "N", defaultValue = "10",
                converter = PositiveIntegerConverter.class,
                description = "Number of graph nodes (default: ${DEFAULT-VALUE}).")
        private int nodes;

        @Option(names = {"-e", "--edges"}, paramLabel = "N", defaultValue = "15",
                converter = NonNegativeIntegerConverter.class,
                description = "Number of graph edges (default: ${DEFAULT-VALUE}).")
        private int edges;

        @Mixin
        private SeedOption seedOption;

        @Override
        public Integer call() {
            long maxEdges = (long) nodes * (nodes - 1) / 2;
            if (edges > maxEdges) {
                throw new ParameterException(spec.commandLine(),
                        "--edges must be at most " + maxEdges + " for " + nodes
                                + " nodes in a simple undirected graph");
            }
            return unavailable();
        }
    }

    @Command(
            name = "visualize",
            description = "Render a data structure or graph as text.",
            footer = {
                    "Examples:",
                    "  smartcity algorithms visualize --structure HEAP --size 8",
                    "  smartcity algorithms visualize --structure GRAPH --size 12 --seed 5"
            })
    public static final class Visualize extends PlannedCommand {

        @Option(names = {"-t", "--structure"}, required = true, paramLabel = "STRUCTURE",
                description = "Structure to render: ${COMPLETION-CANDIDATES}.")
        private Structure structure;

        @Option(names = {"-s", "--size"}, paramLabel = "N", defaultValue = "10",
                converter = PositiveIntegerConverter.class,
                description = "Number of elements (default: ${DEFAULT-VALUE}).")
        private int size;

        @Mixin
        private SeedOption seedOption;
    }
}
