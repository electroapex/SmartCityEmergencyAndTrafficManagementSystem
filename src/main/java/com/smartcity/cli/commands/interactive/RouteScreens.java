package com.smartcity.cli.commands.interactive;

import com.smartcity.algorithms.CityRoadGraph;
import com.smartcity.algorithms.RouteAlgorithm;
import com.smartcity.algorithms.RouteObjective;
import com.smartcity.algorithms.RouteResult;
import com.smartcity.cli.formatters.TuiTheme;
import com.smartcity.domain.enums.CityArea;
import com.smartcity.persistence.json.AreaCatalogEntry;
import com.smartcity.services.RouteService;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Phase 08 Route Optimization dashboard, route selection, result, comparison
 * and history screens.
 */
public final class RouteScreens {

    private RouteScreens() {
    }

    public static TuiScreen menu(TuiContext context) {
        TuiTheme style = ScreenSupport.style(context);
        return new MenuScreen(
                "Route Optimization",
                () -> dashboardHeader(context, style),
                List.of(
                        MenuItem.of("Find Route Using Dijkstra",
                                "Uninformed shortest path with the custom min-heap",
                                () -> ScreenResult.push(selectionForm(context, RouteAlgorithm.DIJKSTRA, style))),
                        MenuItem.of("Find Route Using A*",
                                "Heuristic shortest path with an admissible lower bound",
                                () -> ScreenResult.push(selectionForm(context, RouteAlgorithm.ASTAR, style))),
                        MenuItem.of("Compare Both Algorithms",
                                "Run Dijkstra and A* on the same source and objective",
                                () -> ScreenResult.push(selectionForm(context, null, style))),
                        MenuItem.of("Plan Ambulance Journey",
                                "Assign an emergency call to a hospital with an algorithm",
                                () -> ScreenResult.push(JourneyScreens.planForm(context, style))),
                        MenuItem.of("Active Ambulance Journeys",
                                "Track active journeys, routes, ETAs and rerouting history",
                                () -> ScreenResult.push(JourneyScreens.journeysScreen(context, style))),
                        MenuItem.of("Simulate Road Closure",
                                "Reroute an active journey on a hypothetical graph copy",
                                () -> ScreenResult.push(JourneyScreens.simulateJourneyForm(context, style))),
                        MenuItem.of("Rerouting History",
                                "Filter and inspect persisted automatic rerouting events",
                                () -> ScreenResult.push(JourneyScreens.historyFilterForm(context, style))),
                        MenuItem.of("View Previous Route Results",
                                "Inspect routes calculated in this session",
                                () -> ScreenResult.push(historyTable(context, style))),
                        MenuItem.of("Return to Dashboard",
                                "Back to the main command center",
                                ScreenResult::pop)),
                (item, index) -> switch (index) {
                    case 0 -> style.green("[DIJ]");
                    case 1 -> style.violet("[A*]");
                    case 2 -> style.amber("[CMP]");
                    case 3 -> style.accent("[PLN]");
                    case 4 -> style.teal("[JRN]");
                    case 5 -> style.warningBadge("[SIM]");
                    case 6 -> style.lime("[HIS]");
                    case 7 -> style.infoBadge("[LOG]");
                    default -> style.dim("[ ← ]");
                },
                ScreenResult::pop,
                style);
    }

    static List<String> dashboardHeader(TuiContext context, TuiTheme style) {
        CityRoadGraph graph = context.routing().graph();
        RouteResult latest = context.routing().history().stream().findFirst().orElse(null);
        long activeRoads = graph.activeRoadCount();
        List<String> lines = new ArrayList<>();
        lines.add(style.accent("  ◆  ROUTE OPTIMIZATION"));
        if (latest == null) {
            lines.add("  Starting Area: —  │  Destination Area: —  │  Selected Algorithm: —");
            lines.add("  Calculated Distance: —  │  Estimated Travel Time: —  │  Route Status: —");
            lines.add("  Visited Nodes: —  │  Explored Edges: —  │  Execution Time: —");
        } else {
            lines.add("  Starting Area: " + graph.displayName(latest.sourceId())
                    + "  │  Destination Area: " + graph.displayName(latest.destinationId())
                    + "  │  Selected Algorithm: " + latest.algorithm());
            lines.add("  Calculated Distance: " + formatKm(latest.totalDistanceKm())
                    + "  │  Estimated Travel Time: " + latest.totalTravelTimeMinutes() + " min"
                    + "  │  Route Status: " + (latest.found() ? "FOUND" : "UNREACHABLE"));
            lines.add("  Visited Nodes: " + latest.visitedNodes()
                    + "  │  Explored Edges: " + latest.exploredEdges()
                    + "  │  Execution Time: " + formatMs(latest.executionMillis()));
        }
        lines.add(style.dim("  Network: " + graph.vertexCount() + " areas · " + activeRoads
                + " active roads · closed roads excluded from routing"));
        lines.add(style.dim("  Active ambulance journeys: "
                + context.journeys().activeJourneys().size()
                + "  ·  Rerouting events: "
                + context.journeys().reroutingHistory().size()));
        lines.add("");
        return lines;
    }

    static TuiScreen selectionForm(
            TuiContext context, RouteAlgorithm algorithm, TuiTheme style) {
        String title = algorithm == null ? "Compare Both Algorithms" : "Select Route — " + algorithm.label();
        List<AreaCatalogEntry> areas = context.roads().areas();
        List<FormField> fields = List.of(
                new ChoiceField<>("from", "Starting Area", true, areas,
                        area -> area.displayName() + " [" + area.id() + "]"),
                new ChoiceField<>("to", "Destination Area", true, areas,
                        area -> area.displayName() + " [" + area.id() + "]",
                        areas.size() > 1 ? 1 : 0),
                new ChoiceField<>("objective", "Optimization Objective", true,
                        List.of(RouteObjective.SHORTEST_DISTANCE, RouteObjective.LOWEST_TRAVEL_TIME),
                        objective -> objective == RouteObjective.SHORTEST_DISTANCE
                                ? "Shortest Distance (km)"
                                : "Lowest Estimated Travel Time (min)"));

        return new FormScreen(title, fields, form -> {
            String from = form.<AreaCatalogEntry>choice("from").id();
            String to = form.<AreaCatalogEntry>choice("to").id();
            if (from.equals(to)) {
                throw new IllegalArgumentException(
                        "Starting and destination areas must be different.");
            }
            RouteObjective objective = form.choice("objective");
            if (algorithm == null) {
                RouteService.RouteComparison comparison = context.routing().compare(from, to, objective);
                return ScreenResult.replace(comparisonScreen(context, comparison, from, to, objective, style));
            }
            RouteResult result = context.routing().find(algorithm, from, to, objective);
            return ScreenResult.replace(resultScreen(context, result, style));
        }, ScreenResult::pop, style);
    }

    static TuiScreen resultScreen(TuiContext context, RouteResult result, TuiTheme style) {
        return new MenuScreen(
                result.algorithm() + " Route",
                () -> resultHeader(context, result, style),
                List.of(
                        MenuItem.of("Calculate Another Route",
                                "Choose new areas and objective for " + result.algorithm(),
                                () -> ScreenResult.replace(
                                        selectionForm(context, algorithmOf(result.algorithm()), style))),
                        MenuItem.of("Compare Both Algorithms for This Route",
                                "Run Dijkstra and A* on the same areas and objective",
                                () -> {
                                    RouteService.RouteComparison comparison = context.routing().compare(
                                            result.sourceId(), result.destinationId(), result.objective());
                                    return ScreenResult.replace(comparisonScreen(
                                            context, comparison,
                                            result.sourceId(), result.destinationId(),
                                            result.objective(), style));
                                }),
                        MenuItem.of("Return to Route Dashboard",
                                "Back to the route optimization menu",
                                ScreenResult::pop)),
                (item, index) -> switch (index) {
                    case 0 -> style.accent("[NEW]");
                    case 1 -> style.amber("[CMP]");
                    default -> style.dim("[ ← ]");
                },
                ScreenResult::pop,
                style);
    }

    private static List<String> resultHeader(TuiContext context, RouteResult result, TuiTheme style) {
        CityRoadGraph graph = context.routing().graph();
        List<String> lines = new ArrayList<>();
        lines.add(style.accent("  ◆  " + result.algorithm().toUpperCase(Locale.ROOT)
                + " ROUTE — " + result.objective().label()));
        if (!result.found()) {
            lines.add("  ROUTE STATUS: UNREACHABLE");
            lines.add("  No active path exists from " + graph.displayName(result.sourceId())
                    + " to " + graph.displayName(result.destinationId()) + ".");
            lines.add("  Closed roads and one-way restrictions were honored.");
        } else {
            for (int index = 0; index < result.path().size(); index++) {
                lines.add("  " + graph.displayName(result.path().get(index)));
                if (index < result.roads().size()) {
                    CityRoadGraph.RoadEdge edge = result.roads().get(index);
                    lines.add("     │");
                    lines.add("     ▼  " + edge.roadId()
                            + " · " + String.format(Locale.ROOT, "%.2f km", edge.distanceKm())
                            + " · " + edge.travelTimeMinutes() + " min"
                            + " · " + edge.status().name()
                            + (edge.oneWay() ? " · one-way →" : " · two-way ↔"));
                }
            }
        }
        lines.add("");
        lines.add("  Total distance: " + formatKm(result.totalDistanceKm())
                + "  │  Estimated travel time: " + result.totalTravelTimeMinutes() + " min"
                + "  │  Route status: " + (result.found() ? "FOUND" : "UNREACHABLE"));
        lines.add("  Algorithm: " + result.algorithm()
                + "  │  Visited nodes: " + result.visitedNodes()
                + "  │  Explored edges: " + result.exploredEdges()
                + "  │  Execution time: " + formatMs(result.executionMillis()));
        lines.add(style.dim("  Heuristic: " + result.heuristicModel()));
        lines.add("");
        return lines;
    }

    static TuiScreen comparisonScreen(
            TuiContext context,
            RouteService.RouteComparison comparison,
            String sourceId,
            String destinationId,
            RouteObjective objective,
            TuiTheme style) {
        CityRoadGraph graph = context.routing().graph();
        return new MenuScreen(
                "Algorithm Comparison",
                () -> {
                    RouteResult dijkstra = comparison.dijkstra();
                    RouteResult aStar = comparison.aStar();
                    List<String> lines = new ArrayList<>();
                    lines.add(style.accent("  ◆  ALGORITHM COMPARISON — " + objective.label()));
                    lines.add("  Route: " + graph.displayName(sourceId) + " → " + graph.displayName(destinationId)
                            + "  │  Optimal costs agree: " + (comparison.sameOptimalCost() ? "YES" : "NO"));
                    lines.add("  Route validity: Dijkstra " + status(dijkstra)
                            + "  │  A* " + status(aStar));
                    lines.add("  Dijkstra  : " + summary(dijkstra));
                    lines.add("  A*        : " + summary(aStar));
                    lines.add(style.dim("  Heuristic: " + aStar.heuristicModel()));
                    lines.add(style.dim("  A* is not always faster; performance depends on the graph and heuristic."));
                    lines.add("");
                    return lines;
                },
                List.of(
                        MenuItem.of("Inspect Dijkstra Route",
                                "View the ordered path and execution metrics",
                                () -> ScreenResult.push(resultScreen(context, comparison.dijkstra(), style))),
                        MenuItem.of("Inspect A* Route",
                                "View the ordered path and execution metrics",
                                () -> ScreenResult.push(resultScreen(context, comparison.aStar(), style))),
                        MenuItem.of("Run Another Comparison",
                                "Choose different areas or objective",
                                () -> ScreenResult.replace(selectionForm(context, null, style))),
                        MenuItem.of("Return to Route Dashboard",
                                "Back to the route optimization menu",
                                ScreenResult::pop)),
                (item, index) -> switch (index) {
                    case 0 -> style.green("[DIJ]");
                    case 1 -> style.violet("[A*]");
                    case 2 -> style.amber("[NEW]");
                    default -> style.dim("[ ← ]");
                },
                ScreenResult::pop,
                style);
    }

    static TuiScreen historyTable(TuiContext context, TuiTheme style) {
        return new TableScreen<>(
                "Previous Route Results",
                context.routing()::history,
                List.of(
                        TableColumn.of("Time", result -> {
                            String stamp = TuiFormats.timestamp(result.computedAt());
                            return stamp.substring(Math.max(0, stamp.length() - 11));
                        }),
                        TableColumn.of("Algorithm", RouteResult::algorithm),
                        TableColumn.of("Objective", result -> result.objective()
                                == RouteObjective.SHORTEST_DISTANCE ? "Distance" : "Time"),
                        TableColumn.of("Route", result -> context.routing().graph()
                                .displayName(result.sourceId()) + " → "
                                + context.routing().graph().displayName(result.destinationId())),
                        TableColumn.of("Status", result -> result.found() ? "FOUND" : "UNREACHABLE"),
                        TableColumn.of("Distance", result -> formatKm(result.totalDistanceKm())),
                        TableColumn.of("Time", result -> result.totalTravelTimeMinutes() + " min"),
                        TableColumn.of("Visited", result -> Integer.toString(result.visitedNodes())),
                        TableColumn.of("Exec", result -> formatMs(result.executionMillis()))),
                result -> ScreenResult.push(resultScreen(context, result, style)),
                ScreenResult::pop,
                style);
    }

    private static RouteAlgorithm algorithmOf(String label) {
        for (RouteAlgorithm algorithm : RouteAlgorithm.values()) {
            if (algorithm.label().equals(label)) {
                return algorithm;
            }
        }
        return RouteAlgorithm.DIJKSTRA;
    }

    private static String status(RouteResult result) {
        return result.found() ? "FOUND" : "UNREACHABLE";
    }

    private static String summary(RouteResult result) {
        if (!result.found()) {
            return "UNREACHABLE  │  visited " + result.visitedNodes()
                    + "  │  edges " + result.exploredEdges()
                    + "  │  " + formatMs(result.executionMillis());
        }
        return formatKm(result.totalDistanceKm())
                + "  │  " + result.totalTravelTimeMinutes() + " min"
                + "  │  visited " + result.visitedNodes()
                + "  │  edges " + result.exploredEdges()
                + "  │  " + formatMs(result.executionMillis());
    }

    private static String formatKm(double km) {
        return String.format(Locale.ROOT, "%.2f km", km);
    }

    private static String formatMs(double millis) {
        return String.format(Locale.ROOT, "%.3f ms", millis);
    }
}
