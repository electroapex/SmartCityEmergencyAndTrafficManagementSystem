package com.smartcity.cli.commands.interactive;

import com.smartcity.algorithms.RouteAlgorithm;
import com.smartcity.algorithms.RouteObjective;
import com.smartcity.algorithms.RouteResult;
import com.smartcity.cli.formatters.TuiTheme;
import com.smartcity.domain.enums.CityArea;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class RouteScreensTest {

    @TempDir
    Path tempDirectory;

    private final TuiTheme plain = new TuiTheme(false);
    private TuiContext context;

    @BeforeEach
    void setUp() {
        TuiTestContext.Harness harness = TuiTestContext.create(tempDirectory);
        context = harness.context();
        harness.roads().add(CityArea.GULBERG, CityArea.MODEL_TOWN, 5.2, 14, false, 1.2);
        harness.roads().add(CityArea.MODEL_TOWN, CityArea.JOHAR_TOWN, 4.5, 12, true, null);
    }

    @Test
    void dashboardShowsFiveOptionsAndEmptyKpiState() {
        List<String> body = RouteScreens.menu(context).body(118, 34);
        String rendered = String.join("\n", body);

        for (String field : List.of("Starting Area:", "Destination Area:", "Selected Algorithm:",
                "Calculated Distance:", "Estimated Travel Time:", "Visited Nodes:",
                "Explored Edges:", "Execution Time:", "Route Status:", "closed roads excluded",
                "Active ambulance journeys:")) {
            assertTrue(rendered.contains(field), () -> "missing dashboard field: " + field);
        }
        assertEquals(9, body.stream().filter(line -> List.of(
                "[DIJ]", "[A*]", "[CMP]", "[PLN]", "[JRN]", "[SIM]", "[HIS]", "[LOG]", "[ ← ]")
                .stream().anyMatch(line::contains)).count());
        assertTrue(rendered.contains("Find Route Using Dijkstra"));
        assertTrue(rendered.contains("Find Route Using A*"));
        assertTrue(rendered.contains("Compare Both Algorithms"));
        assertTrue(rendered.contains("Plan Ambulance Journey"));
        assertTrue(rendered.contains("Active Ambulance Journeys"));
        assertTrue(rendered.contains("Simulate Road Closure"));
        assertTrue(rendered.contains("Rerouting History"));
        assertTrue(rendered.contains("View Previous Route Results"));
        assertTrue(rendered.contains("Return to Dashboard"));
    }

    @Test
    void selectionFormOffersAreasAndBothObjectives() {
        TuiScreen form = RouteScreens.selectionForm(context, RouteAlgorithm.DIJKSTRA, plain);
        String rendered = String.join("\n", form.body(118, 30));

        assertTrue(rendered.contains("Starting Area"));
        assertTrue(rendered.contains("Destination Area"));
        assertTrue(rendered.contains("Optimization Objective"));
        assertTrue(rendered.contains("Gulberg [GULBERG]"));
        assertTrue(rendered.contains("Shortest Distance (km)"));

        form.handle(com.smartcity.cli.interactive.KeyStroke.of(
                com.smartcity.cli.interactive.TerminalKey.TAB));
        form.handle(com.smartcity.cli.interactive.KeyStroke.of(
                com.smartcity.cli.interactive.TerminalKey.TAB));
        form.handle(com.smartcity.cli.interactive.KeyStroke.of(
                com.smartcity.cli.interactive.TerminalKey.RIGHT));
        assertTrue(String.join("\n", form.body(118, 30))
                .contains("Lowest Estimated Travel Time (min)"));
    }

    @Test
    void resultScreenRendersOrderedRouteAndExecutionMetrics() {
        RouteResult result = context.routing().find(
                RouteAlgorithm.DIJKSTRA, "GULBERG", "JOHAR_TOWN", RouteObjective.SHORTEST_DISTANCE);
        List<String> body = RouteScreens.resultScreen(context, result, plain).body(118, 40);
        String rendered = String.join("\n", body);

        assertTrue(rendered.contains("DIJKSTRA ROUTE — Shortest Distance"));
        assertTrue(rendered.contains("Gulberg"));
        assertTrue(rendered.contains("Model Town"));
        assertTrue(rendered.contains("Johar Town"));
        assertTrue(rendered.contains("R-001"));
        assertTrue(rendered.contains("R-002"));
        assertTrue(rendered.contains("9.70 km"));
        assertTrue(rendered.contains("26 min"));
        assertTrue(rendered.contains("Visited nodes:"));
        assertTrue(rendered.contains("Explored edges:"));
        assertTrue(rendered.contains("Execution time:"));
        assertTrue(rendered.contains("ROUTE STATUS") || rendered.contains("Route status: FOUND"));
        assertTrue(rendered.contains("Calculate Another Route"));
        assertTrue(rendered.contains("Return to Route Dashboard"));
    }

    @Test
    void comparisonScreenShowsBothAlgorithmsAndHeuristicCaveat() {
        var comparison = context.routing().compare(
                "GULBERG", "JOHAR_TOWN", RouteObjective.SHORTEST_DISTANCE);
        String rendered = String.join("\n", RouteScreens.comparisonScreen(
                context, comparison, "GULBERG", "JOHAR_TOWN",
                RouteObjective.SHORTEST_DISTANCE, plain).body(118, 34));

        assertTrue(rendered.contains("ALGORITHM COMPARISON"));
        assertTrue(rendered.contains("Optimal costs agree: YES"));
        assertTrue(rendered.contains("Dijkstra"));
        assertTrue(rendered.contains("A*"));
        assertTrue(rendered.contains("Calibrated great-circle lower bound"));
        assertTrue(rendered.contains("A* is not always faster"));
        assertTrue(rendered.contains("Inspect Dijkstra Route"));
        assertTrue(rendered.contains("Inspect A* Route"));
    }

    @Test
    void historyTableListsCalculatedRoutes() {
        context.routing().find(
                RouteAlgorithm.DIJKSTRA, "GULBERG", "JOHAR_TOWN", RouteObjective.SHORTEST_DISTANCE);
        context.routing().find(
                RouteAlgorithm.ASTAR, "GULBERG", "MODEL_TOWN", RouteObjective.LOWEST_TRAVEL_TIME);

        String rendered = String.join("\n",
                RouteScreens.historyTable(context, plain).body(118, 34));

        assertTrue(rendered.contains("PREVIOUS ROUTE RESULTS"));
        assertTrue(rendered.contains("Dijkstra"));
        assertTrue(rendered.contains("A*"));
        assertTrue(rendered.contains("FOUND"));
        assertTrue(rendered.contains("118-char table"));
    }
}
