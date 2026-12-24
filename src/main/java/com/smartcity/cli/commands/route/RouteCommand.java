package com.smartcity.cli.commands.route;

import com.smartcity.algorithms.CityRoadGraph;
import com.smartcity.algorithms.RouteObjective;
import com.smartcity.algorithms.RouteResult;
import com.smartcity.cli.ExitCodes;
import com.smartcity.cli.commands.BaseCommand;
import com.smartcity.cli.commands.GroupCommand;
import com.smartcity.cli.formatters.Output;
import com.smartcity.cli.validation.IdentifierConverter;
import com.smartcity.domain.enums.CityArea;
import com.smartcity.services.RoadService;
import com.smartcity.services.RouteService;
import picocli.CommandLine.Command;
import picocli.CommandLine.Option;
import picocli.CommandLine.ParameterException;

import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.Callable;

@Command(
        name = "route",
        description = "Compute and compare shortest emergency routes.",
        footer = {
                "Examples:",
                "  smartcity route dijkstra --from GULBERG --to JOHAR_TOWN",
                "  smartcity route astar --from GULBERG --to DHA --objective LOWEST_TRAVEL_TIME",
                "  smartcity route compare --from SHAHDARA --to ANARKALI --show-path"
        },
        subcommands = {
                RouteCommand.Dijkstra.class,
                RouteCommand.Astar.class,
                RouteCommand.Compare.class
        })
public final class RouteCommand extends GroupCommand {

    /** Shared validated options for all route queries. */
    private abstract static class RouteQuery extends BaseCommand implements Callable<Integer> {

        @Option(names = "--from", required = true, paramLabel = "AREA",
                converter = IdentifierConverter.class,
                description = "Starting city area: ${COMPLETION-CANDIDATES}.")
        private String from;

        @Option(names = "--to", required = true, paramLabel = "AREA",
                converter = IdentifierConverter.class,
                description = "Destination city area: ${COMPLETION-CANDIDATES}.")
        private String to;

        @Option(names = "--objective", paramLabel = "OBJECTIVE",
                defaultValue = "SHORTEST_DISTANCE",
                description = "Cost objective: ${COMPLETION-CANDIDATES} (default: ${DEFAULT-VALUE}).")
        protected RouteObjective objective;

        @Option(names = "--traffic-aware",
                description = "Scale edge costs by each road's traffic weight.")
        protected boolean trafficAware;

        protected final RouteService routes;
        protected final RoadService roads;
        protected final Output output;

        protected RouteQuery(RouteService routes, RoadService roads, Output output) {
            this.routes = Objects.requireNonNull(routes, "routes");
            this.roads = Objects.requireNonNull(roads, "roads");
            this.output = Objects.requireNonNull(output, "output");
        }

        @Override
        public Integer call() {
            if (from.equalsIgnoreCase(to)) {
                throw new ParameterException(spec.commandLine(),
                        "--from and --to must be different areas");
            }
            CityArea source = requireArea("--from", from);
            CityArea destination = requireArea("--to", to);
            return execute(source, destination);
        }

        protected abstract Integer execute(CityArea source, CityArea destination);

        private CityArea requireArea(String option, String value) {
            try {
                return CityArea.valueOf(value.toUpperCase(Locale.ROOT));
            } catch (IllegalArgumentException exception) {
                throw new ParameterException(spec.commandLine(),
                        option + " '" + value + "' is not a registered Lahore area");
            }
        }

        protected String label(CityArea area) {
            return area.displayName() + " [" + area.name() + "]";
        }

        protected void printResult(RouteResult result, boolean showPath) {
            CityRoadGraph graph = routes.graph();
            output.heading(result.algorithm() + " route — " + result.objective().label());
            if (!result.found()) {
                output.warning("No active route from " + label(CityArea.valueOf(result.sourceId()))
                        + " to " + label(CityArea.valueOf(result.destinationId())) + ".");
                return;
            }
            Map<String, String> details = new LinkedHashMap<>();
            details.put("Status", "FOUND");
            details.put("Route", pathLine(graph, result));
            details.put("Total distance", String.format(Locale.ROOT, "%.2f km", result.totalDistanceKm()));
            details.put("Estimated travel time", result.totalTravelTimeMinutes() + " min");
            details.put("Optimized cost", String.format(Locale.ROOT, "%.4f", result.totalCost()));
            details.put("Visited nodes", Integer.toString(result.visitedNodes()));
            details.put("Explored edges", Integer.toString(result.exploredEdges()));
            details.put("Execution time",
                    String.format(Locale.ROOT, "%.3f ms", result.executionMillis()));
            output.keyValues(details);
            if (showPath) {
                output.println("Ordered path:");
                for (int index = 0; index < result.path().size(); index++) {
                    String prefix = index == 0 ? "  " : "  → ";
                    String road = index < result.roads().size()
                            ? "  [" + result.roads().get(index).roadId() + "]" : "";
                    output.println(prefix + graph.displayName(result.path().get(index)) + road);
                }
            }
        }

        private String pathLine(CityRoadGraph graph, RouteResult result) {
            return result.path().stream().map(graph::displayName)
                    .collect(java.util.stream.Collectors.joining(" → "));
        }
    }

    @Command(
            name = "dijkstra",
            description = "Find the shortest route with Dijkstra's algorithm.",
            footer = {
                    "Examples:",
                    "  smartcity route dijkstra --from GULBERG --to JOHAR_TOWN",
                    "  smartcity route dijkstra --from DHA --to CANTT --objective LOWEST_TRAVEL_TIME"
            })
    public static final class Dijkstra extends RouteQuery {

        @Option(names = "--show-path", description = "Print the ordered area sequence.")
        private boolean showPath;

        public Dijkstra(RouteService routes, RoadService roads, Output output) {
            super(routes, roads, output);
        }

        @Override
        protected Integer execute(CityArea source, CityArea destination) {
            RouteResult result = routes.find(
                    com.smartcity.algorithms.RouteAlgorithm.DIJKSTRA,
                    source.name(), destination.name(), objective, trafficAware);
            printResult(result, showPath);
            return ExitCodes.OK;
        }
    }

    @Command(
            name = "astar",
            description = "Find the shortest route with A* search.",
            footer = {
                    "Examples:",
                    "  smartcity route astar --from GULBERG --to JOHAR_TOWN",
                    "  smartcity route astar --from SHAHDARA --to DHA --traffic-aware"
            })
    public static final class Astar extends RouteQuery {

        @Option(names = "--show-path", description = "Print the ordered area sequence.")
        private boolean showPath;

        public Astar(RouteService routes, RoadService roads, Output output) {
            super(routes, roads, output);
        }

        @Override
        protected Integer execute(CityArea source, CityArea destination) {
            RouteResult result = routes.find(
                    com.smartcity.algorithms.RouteAlgorithm.ASTAR,
                    source.name(), destination.name(), objective, trafficAware);
            printResult(result, showPath);
            return ExitCodes.OK;
        }
    }

    @Command(
            name = "compare",
            description = "Compare Dijkstra and A* on the same network state.",
            footer = {
                    "Examples:",
                    "  smartcity route compare --from GULBERG --to JOHAR_TOWN",
                    "  smartcity route compare --from SHAHDARA --to ANARKALI --show-path"
            })
    public static final class Compare extends RouteQuery {

        @Option(names = "--show-path", description = "Include the resulting paths in the comparison.")
        private boolean showPath;

        public Compare(RouteService routes, RoadService roads, Output output) {
            super(routes, roads, output);
        }

        @Override
        protected Integer execute(CityArea source, CityArea destination) {
            RouteService.RouteComparison comparison = routes.compare(
                    source.name(), destination.name(), objective, trafficAware);
            output.heading("Algorithm comparison — " + objective.label());
            Map<String, String> details = new LinkedHashMap<>();
            details.put("Route", label(source) + " → " + label(destination));
            details.put("Optimal costs agree", comparison.sameOptimalCost() ? "YES" : "NO");
            details.put("Dijkstra distance / time", format(comparison.dijkstra()));
            details.put("A* distance / time", format(comparison.aStar()));
            details.put("Dijkstra visited / edges",
                    comparison.dijkstra().visitedNodes() + " / " + comparison.dijkstra().exploredEdges());
            details.put("A* visited / edges",
                    comparison.aStar().visitedNodes() + " / " + comparison.aStar().exploredEdges());
            details.put("Dijkstra execution",
                    String.format(Locale.ROOT, "%.3f ms", comparison.dijkstra().executionMillis()));
            details.put("A* execution",
                    String.format(Locale.ROOT, "%.3f ms", comparison.aStar().executionMillis()));
            output.keyValues(details);
            output.println("A* is not guaranteed to be faster; performance depends on the graph and heuristic.");
            if (showPath) {
                printResult(comparison.dijkstra(), true);
                printResult(comparison.aStar(), true);
            }
            return ExitCodes.OK;
        }

        private String format(RouteResult result) {
            return result.found()
                    ? String.format(Locale.ROOT, "%.2f km / %d min",
                            result.totalDistanceKm(), result.totalTravelTimeMinutes())
                    : "UNREACHABLE";
        }
    }
}
