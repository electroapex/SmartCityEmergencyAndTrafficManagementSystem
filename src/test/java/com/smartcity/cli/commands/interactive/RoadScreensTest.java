package com.smartcity.cli.commands.interactive;

import com.smartcity.cli.formatters.TuiTheme;
import com.smartcity.domain.enums.CityArea;
import com.smartcity.domain.enums.RoadStatus;
import com.smartcity.domain.models.Road;
import com.smartcity.services.RoadService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class RoadScreensTest {

    @TempDir
    Path tempDirectory;

    private final TuiTheme plain = new TuiTheme(false);
    private TuiContext context;
    private RoadService roads;

    @BeforeEach
    void setUp() {
        TuiTestContext.Harness harness = TuiTestContext.create(tempDirectory);
        context = harness.context();
        roads = harness.roads();
    }

    @Test
    void roadMenuShowsTenOptionsWithDescriptionsAndLiveKpis() {
        TuiScreen menu = RoadScreens.menu(context);
        List<String> body = menu.body(118, 34);
        String rendered = String.join("\n", body);

        assertTrue(rendered.contains("Areas: 12"));
        assertTrue(rendered.contains("Roads: 0"));
        assertTrue(rendered.contains("Active: 0"));
        assertTrue(rendered.contains("Closed: 0"));
        assertTrue(rendered.contains("Network connections: 0"));
        assertTrue(rendered.contains("Validation: PASS"));

        for (String option : List.of(
                "View City Areas", "View Road Network", "Add Road", "Road Closure Management",
                "Close Road", "Reopen Road",
                "Update Road Information", "Remove Road", "Inspect Adjacency List",
                "Graph Connectivity Analysis", "Return to Dashboard")) {
            assertTrue(rendered.contains(option), () -> "missing option: " + option);
        }
        assertEquals(11, body.stream().filter(line -> List.of(
                        "[ARE]", "[NET]", "[ADD]", "[CLO]", "[CLS]", "[OPN]",
                        "[UPD]", "[DEL]", "[ADJ]", "[BFS]", "[ ← ]")
                .stream().anyMatch(line::contains)).count());
    }

    @Test
    void addFormContainsEveryRequiredFieldAndUsesPredefinedAreas() {
        TuiScreen form = RoadScreens.addForm(context, plain);
        String rendered = String.join("\n", form.body(118, 30));

        for (String field : List.of("Starting Area", "Destination Area", "Distance (km)",
                "Estimated Travel Time (min)", "Road Type", "Direction", "Initial Status",
                "Traffic Weight")) {
            assertTrue(rendered.contains(field), () -> "missing field: " + field);
        }
        assertTrue(rendered.contains("Gulberg [GULBERG]"));
        assertTrue(rendered.contains("Two-way (bidirectional)"));
        assertTrue(rendered.contains("OPEN (active routing)"));
    }

    @Test
    void areasAndRoadsTablesShowLiveStoredData() {
        Road road = roads.add(CityArea.GULBERG, CityArea.MODEL_TOWN, 5.2, 14, false, 1.2);

        TuiScreen areasScreen = RoadScreens.areasTable(context, plain);
        String firstPage = String.join("\n", areasScreen.body(118, 34));
        assertTrue(firstPage.contains("GULBERG"));
        assertTrue(firstPage.contains("Model Town"));
        areasScreen.handle(com.smartcity.cli.interactive.KeyStroke.of(
                com.smartcity.cli.interactive.TerminalKey.PAGE_DOWN));
        assertTrue(String.join("\n", areasScreen.body(118, 34)).contains("ANARKALI"));

        String table = String.join("\n", RoadScreens.roadsTable(context, plain).body(118, 34));
        assertTrue(table.contains(road.roadId()));
        assertTrue(table.contains("5.20 km"));
        assertTrue(table.contains("OPEN"));
        assertTrue(table.contains("118-char table"));
    }

    @Test
    void adjacencyScreenDisplaysActualStoredRoadsAndValidation() {
        Road road = roads.addRoad(CityArea.GULBERG, CityArea.MODEL_TOWN, 5.2, 14,
                RoadStatus.OPEN, 1.25, false, "Arterial", "");
        roads.close(road.roadId(), "Construction");

        String rendered = String.join("\n", RoadGraphScreens.adjacency(context, plain).body(118, 100));

        assertTrue(rendered.contains("Adjacency list: 12 areas, 1 roads, 2 stored connections"));
        assertTrue(rendered.contains("Gulberg [GULBERG]:"));
        assertTrue(rendered.contains("Model Town"));
        assertTrue(rendered.contains("5.2 km"));
        assertTrue(rendered.contains("CLOSED"));
        assertTrue(rendered.contains(road.roadId()));
        assertTrue(rendered.contains("Graph validation: PASS"));
        assertFalse(rendered.contains("R-999"));
    }

    @Test
    void connectivityScreenDistinguishesDirectedAndUndirectedReachability() {
        roads.addRoad(CityArea.GULBERG, CityArea.MODEL_TOWN, 5.2, 14,
                RoadStatus.OPEN, null, true, "Arterial", "");
        roads.addRoad(CityArea.MODEL_TOWN, CityArea.JOHAR_TOWN, 4.5, 12,
                RoadStatus.OPEN, null, false, "Collector", "");

        TuiScreen screen = RoadGraphScreens.connectivityResult(
                context, "JOHAR_TOWN", true, plain);
        String rendered = String.join("\n", screen.body(118, 40));
        String[] parts = rendered.split("\nDIRECTED VIEW");

        assertEquals(2, parts.length);
        assertTrue(parts[0].contains("UNDIRECTED VIEW"));
        assertTrue(parts[0].contains("BFS reachable: 3/12"));
        assertTrue(parts[0].contains("DFS reachable: 3/12"));
        assertTrue(parts[1].contains("BFS reachable: 2/12"));
        assertTrue(parts[1].contains("DFS reachable: 2/12"));
        assertTrue(parts[1].contains("one-way roads are honored"));
        assertTrue(rendered.contains("Connected network: NO"));
        assertTrue(rendered.contains("Strongly connected: NO"));
    }

    @Test
    void roadDetailAndHistoryShowClosureEvents() {
        Road road = roads.add(CityArea.DHA, CityArea.CANTT, 3.8, 10, false, null);
        roads.close(road.roadId(), "Flooding");

        String detail = String.join("\n", RoadScreens.roadDetail(context, road.roadId(), plain)
                .body(118, 34));
        assertTrue(detail.contains("ROAD DETAILS — " + road.roadId()));
        assertTrue(detail.contains("CLOSED"));
        assertTrue(detail.contains("Flooding"));
        assertTrue(detail.contains("Change Road Status"));
        assertTrue(detail.contains("View Closure History"));

        String history = String.join("\n", RoadScreens.historyInfo(context, road.roadId(), plain)
                .body(118, 34));
        assertTrue(history.contains("CLOSED"));
        assertTrue(history.contains("CREATED"));
        assertTrue(history.contains("Flooding"));
    }

    @Test
    void closureAndReopenFormsFilterEligibleRoads() {
        Road road = roads.add(CityArea.GULBERG, CityArea.DHA, 7.4, 18, true, null);
        roads.close(road.roadId());

        String closeBody = String.join("\n",
                RoadScreens.statusForm(context, null, RoadStatus.CLOSED, plain).body(118, 30));
        assertTrue(closeBody.contains("(no options)"));

        String reopenBody = String.join("\n",
                RoadScreens.statusForm(context, null, RoadStatus.OPEN, plain).body(118, 30));
        assertTrue(reopenBody.contains(road.roadId()));
        assertTrue(reopenBody.contains("Reopening Note"));
    }
}
