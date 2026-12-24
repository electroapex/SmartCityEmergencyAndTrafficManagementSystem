package com.smartcity.cli.commands.interactive;

import com.smartcity.algorithms.CityRoadGraph;
import com.smartcity.cli.formatters.TuiTheme;
import com.smartcity.persistence.json.AreaCatalogEntry;

import java.util.ArrayList;
import java.util.List;

/**
 * Adjacency-list inspection and BFS/DFS connectivity screens. Both render data
 * computed live from the stored road graph rather than hardcoded examples.
 */
public final class RoadGraphScreens {

    private RoadGraphScreens() {
    }

    public static TuiScreen adjacency(TuiContext context, TuiTheme style) {
        return new InfoScreen(
                "Adjacency List",
                () -> {
                    List<String> lines = new ArrayList<>(context.roads().adjacencyLines());
                    CityRoadGraph.ValidationResult validation = context.roads().validateGraph();
                    lines.add("");
                    lines.add("Graph validation: " + (validation.valid()
                            ? "PASS — vertices and adjacency entries are consistent"
                            : "FAIL — " + String.join(" | ", validation.issues())));
                    return lines;
                },
                ScreenResult::pop,
                style);
    }

    public static TuiScreen connectivityForm(TuiContext context, TuiTheme style) {
        List<FormField> fields = List.of(
                new ChoiceField<>("start", "Starting Area", true,
                        context.roads().areas(),
                        area -> area.displayName() + " [" + area.id() + "]"),
                new ChoiceField<>("scope", "Road Scope", true,
                        List.of(true, false),
                        activeOnly -> activeOnly
                                ? "Active roads only (closed excluded)"
                                : "All stored roads (including closed)"));

        return new FormScreen("Graph Connectivity Analysis", fields, form -> {
            String startId = form.<AreaCatalogEntry>choice("start").id();
            boolean activeOnly = form.choice("scope");
            return ScreenResult.replace(connectivityResult(context, startId, activeOnly, style));
        }, ScreenResult::pop, style);
    }

    static TuiScreen connectivityResult(
            TuiContext context, String startId, boolean activeOnly, TuiTheme style) {
        return new InfoScreen(
                "Connectivity: " + context.roads().graph().displayName(startId),
                () -> connectivityLines(context, startId, activeOnly),
                ScreenResult::pop,
                style);
    }

    private static List<String> connectivityLines(
            TuiContext context, String startId, boolean activeOnly) {
        CityRoadGraph graph = context.roads().graph();
        CityRoadGraph.ConnectivityReport report = context.roads().connectivity(activeOnly);
        String scope = activeOnly
                ? "Active roads only (CLOSED roads excluded from traversal)"
                : "All stored roads (including CLOSED roads)";
        String origin = graph.displayName(startId) + " [" + startId + "]";

        List<String> lines = new ArrayList<>();
        lines.add("Connectivity analysis from " + origin);
        lines.add("Scope: " + scope);
        lines.add("Network: " + graph.vertexCount() + " areas, " + graph.edgeCount()
                + " roads, " + graph.connectionCount() + " adjacency connections");
        lines.add("");
        lines.add("UNDIRECTED VIEW — every road is treated as two-way");
        lines.add("  Connected network: " + yesNo(report.undirectedConnected())
                + "   |   Connected components: " + report.undirectedComponents().size());
        appendTraversal(lines, graph, graph.bfs(startId, false, activeOnly));
        appendTraversal(lines, graph, graph.dfs(startId, false, activeOnly));
        lines.add("  Component groups: " + formatComponents(graph, report.undirectedComponents()));
        lines.add("");
        lines.add("DIRECTED VIEW — one-way roads are honored");
        lines.add("  Strongly connected: " + yesNo(report.directedStronglyConnected())
                + "   |   Strongly connected components: " + report.directedComponents().size());
        appendTraversal(lines, graph, graph.bfs(startId, true, activeOnly));
        appendTraversal(lines, graph, graph.dfs(startId, true, activeOnly));
        lines.add("  SCC groups: " + formatComponents(graph, report.directedComponents()));
        lines.add("");
        lines.add("One-way roads impose directional reachability: an area can be reachable");
        lines.add("in the undirected view while remaining unreachable in the directed view.");
        return lines;
    }

    private static void appendTraversal(
            List<String> lines, CityRoadGraph graph, CityRoadGraph.TraversalResult result) {
        lines.add("  " + result.algorithm() + " reachable: " + result.reachable().size()
                + "/" + graph.vertexCount()
                + "   |   order: " + names(graph, result.order()));
        lines.add("  " + result.algorithm() + " unreachable: " + names(graph, result.unreachable()));
    }

    private static String names(CityRoadGraph graph, List<String> ids) {
        if (ids.isEmpty()) {
            return "(none)";
        }
        return ids.stream().map(graph::displayName).collect(java.util.stream.Collectors.joining(" → "));
    }

    private static String names(CityRoadGraph graph, java.util.Set<String> ids) {
        if (ids.isEmpty()) {
            return "(none)";
        }
        return ids.stream().map(graph::displayName).collect(java.util.stream.Collectors.joining(", "));
    }

    private static String formatComponents(CityRoadGraph graph, List<List<String>> groups) {
        if (groups.isEmpty()) {
            return "(none)";
        }
        List<String> formatted = new ArrayList<>();
        for (List<String> group : groups) {
            formatted.add("[" + names(graph, group) + "]");
        }
        return String.join(" ", formatted);
    }

    private static String yesNo(boolean value) {
        return value ? "YES" : "NO";
    }
}
