package com.smartcity.cli.commands.route;

import com.smartcity.cli.commands.GroupCommand;
import com.smartcity.cli.commands.PlannedCommand;
import com.smartcity.cli.validation.IdentifierConverter;
import picocli.CommandLine.Command;
import picocli.CommandLine.Option;
import picocli.CommandLine.ParameterException;

@Command(
        name = "route",
        description = "Compute and compare emergency routes.",
        footer = {
                "Examples:",
                "  smartcity route dijkstra --from NODE-01 --to NODE-09",
                "  smartcity route astar --from NODE-01 --to NODE-09",
                "  smartcity route compare --from NODE-01 --to NODE-09"
        },
        subcommands = {
                RouteCommand.Dijkstra.class,
                RouteCommand.Astar.class,
                RouteCommand.Compare.class
        })
public final class RouteCommand extends GroupCommand {

    /**
     * Shared query options and cross-field validation for route commands.
     */
    private abstract static class RouteQuery extends PlannedCommand {

        @Option(names = "--from", required = true, paramLabel = "NODE_ID",
                converter = IdentifierConverter.class, description = "Starting node identifier.")
        private String from;

        @Option(names = "--to", required = true, paramLabel = "NODE_ID",
                converter = IdentifierConverter.class, description = "Destination node identifier.")
        private String to;

        @Option(names = "--traffic-aware", description = "Include live traffic weights in the cost.")
        private boolean trafficAware;

        @Override
        public Integer call() {
            if (from.equalsIgnoreCase(to)) {
                throw new ParameterException(spec.commandLine(), "--from and --to must be different nodes");
            }
            return unavailable();
        }
    }

    @Command(
            name = "dijkstra",
            description = "Find the shortest route with Dijkstra's algorithm.",
            footer = {
                    "Examples:",
                    "  smartcity route dijkstra --from NODE-01 --to NODE-09",
                    "  smartcity route dijkstra --from NODE-01 --to NODE-09 --traffic-aware"
            })
    public static final class Dijkstra extends RouteQuery {
    }

    @Command(
            name = "astar",
            description = "Find the shortest route with A* search.",
            footer = {
                    "Examples:",
                    "  smartcity route astar --from NODE-01 --to NODE-09",
                    "  smartcity route astar --from NODE-01 --to NODE-09 --traffic-aware"
            })
    public static final class Astar extends RouteQuery {
    }

    @Command(
            name = "compare",
            description = "Compare route algorithms on the same query.",
            footer = {
                    "Examples:",
                    "  smartcity route compare --from NODE-01 --to NODE-09",
                    "  smartcity route compare --from NODE-01 --to NODE-09 --show-path"
            })
    public static final class Compare extends RouteQuery {

        @Option(names = "--show-path", description = "Include the resulting path in the comparison.")
        private boolean showPath;
    }
}
