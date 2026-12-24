package com.smartcity.algorithms;

import com.smartcity.common.exceptions.EntityNotFoundException;
import com.smartcity.domain.enums.CityArea;
import com.smartcity.domain.enums.RoadStatus;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.function.ToDoubleFunction;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AStarRouteFinderTest {

    private final AStarRouteFinder aStar = new AStarRouteFinder();
    private final DijkstraRouteFinder dijkstra = new DijkstraRouteFinder();

    private static CityRoadGraph sampleGraph() {
        CityRoadGraph graph = new CityRoadGraph();
        for (CityArea area : CityArea.values()) {
            graph.addVertex(area.name(), area.displayName());
        }
        edge(graph, "R-001", CityArea.GULBERG, CityArea.MODEL_TOWN, 5.2, 14, false, 1.2);
        edge(graph, "R-002", CityArea.MODEL_TOWN, CityArea.JOHAR_TOWN, 7.5, 18, true, 1.1);
        edge(graph, "R-003", CityArea.GULBERG, CityArea.CANTT, 3.8, 9, false, null);
        edge(graph, "R-004", CityArea.CANTT, CityArea.DHA, 8.4, 22, false, 1.5);
        edge(graph, "R-005", CityArea.GULBERG, CityArea.GARDEN_TOWN, 2.6, 7, false, null);
        edge(graph, "R-006", CityArea.GARDEN_TOWN, CityArea.JOHAR_TOWN, 4.5, 12, false, 1.3);
        edge(graph, "R-007", CityArea.DHA, CityArea.JOHAR_TOWN, 5.0, 14, false, null);
        edge(graph, "R-008", CityArea.MODEL_TOWN, CityArea.SHAHDARA, 12.0, 25, false, null);
        edge(graph, "R-009", CityArea.GULBERG, CityArea.ANARKALI, 4.2, 10, true, null);
        return graph;
    }

    private static void edge(
            CityRoadGraph graph, String id, CityArea a, CityArea b,
            double km, int minutes, boolean oneWay, Double traffic) {
        graph.addEdge(new CityRoadGraph.RoadEdge(
                id, a.name(), b.name(), km, minutes, RoadStatus.OPEN, traffic, oneWay));
    }

    @Test
    void heuristicIsAdmissibleAndConsistentForEveryObjectiveAndTrafficSetting() {
        CityRoadGraph graph = sampleGraph();
        List<String> areas = List.of(
                "GULBERG", "MODEL_TOWN", "CANTT", "JOHAR_TOWN",
                "GARDEN_TOWN", "DHA", "SHAHDARA", "ANARKALI");

        for (RouteObjective objective : RouteObjective.values()) {
            for (boolean trafficAware : List.of(false, true)) {
                ToDoubleFunction<CityRoadGraph.RoadEdge> cost = objective.costFunction(trafficAware);
                for (String goal : areas) {
                    AStarHeuristic heuristic = new AStarHeuristic(
                            graph, goal, objective, trafficAware);
                    assertTrue(heuristic.minCostPerKm() > 0, "expected calibrated positive scale");
                    assertTrue(heuristic.description().contains("Calibrated great-circle lower bound"));
                    assertEquals(0.0, heuristic.estimate(goal), 1e-9);

                    for (String area : areas) {
                        if (!area.equals(goal)) {
                            double trueCost = ReferenceShortestPath.cost(graph, area, goal, cost);
                            assertTrue(heuristic.estimate(area) <= trueCost + 1e-6,
                                    () -> "inadmissible h(" + area + " -> " + goal + ") for " + objective);
                        }
                    }
                    List<CityRoadGraph.RoadEdge> active = graph.edges().stream()
                            .filter(CityRoadGraph.RoadEdge::isActive).toList();
                    for (CityRoadGraph.RoadEdge e : active) {
                        assertTrue(heuristic.estimate(e.fromId())
                                        <= cost.applyAsDouble(e) + heuristic.estimate(e.toId()) + 1e-6,
                                () -> "inconsistent heuristic on " + e.roadId() + " for " + objective);
                    }
                }
            }
        }
    }

    @Test
    void matchesDijkstraAndReferenceOnAllPairsAndObjectives() {
        CityRoadGraph graph = sampleGraph();
        List<String> areas = List.of(
                "GULBERG", "MODEL_TOWN", "CANTT", "JOHAR_TOWN",
                "GARDEN_TOWN", "DHA", "SHAHDARA", "ANARKALI");

        for (RouteObjective objective : RouteObjective.values()) {
            for (String source : areas) {
                for (String destination : areas) {
                    if (source.equals(destination)) {
                        continue;
                    }
                    RouteResult expected = dijkstra.find(graph, source, destination, objective);
                    RouteResult actual = aStar.find(graph, source, destination, objective);
                    assertEquals(expected.found(), actual.found(),
                            () -> source + " -> " + destination + " " + objective);
                    if (expected.found()) {
                        assertEquals(expected.totalCost(), actual.totalCost(), 1e-6,
                                () -> source + " -> " + destination + " " + objective);
                        if (objective == RouteObjective.SHORTEST_DISTANCE) {
                            assertEquals(expected.totalDistanceKm(), actual.totalDistanceKm(), 1e-6);
                        } else {
                            assertEquals(expected.totalTravelTimeMinutes(), actual.totalTravelTimeMinutes());
                        }
                        assertEquals(ReferenceShortestPath.cost(
                                        graph, source, destination, objective::edgeCost),
                                actual.totalCost(), 1e-6);
                        assertValidPath(graph, actual);
                    }
                }
            }
        }
    }

    @Test
    void reconstructsAPathThatHonorsDirectionAndActiveRoads() {
        CityRoadGraph graph = sampleGraph();
        graph.replaceEdge(graph.searchEdge("R-005").orElseThrow().withStatus(RoadStatus.CLOSED));

        RouteResult result = aStar.find(graph, "GULBERG", "JOHAR_TOWN", RouteObjective.SHORTEST_DISTANCE);

        assertTrue(result.found());
        assertValidPath(graph, result);
        assertFalse(result.roads().stream().anyMatch(edge -> edge.roadId().equals("R-005")));
        assertEquals(dijkstra.find(graph, "GULBERG", "JOHAR_TOWN",
                RouteObjective.SHORTEST_DISTANCE).totalCost(), result.totalCost(), 1e-6);
    }

    @Test
    void reportsUnreachableDestinationAndRejectsInvalidInput() {
        CityRoadGraph graph = sampleGraph();
        graph.replaceEdge(graph.searchEdge("R-009").orElseThrow().withStatus(RoadStatus.CLOSED));
        RouteResult result = aStar.find(graph, "SHAHDARA", "ANARKALI", RouteObjective.SHORTEST_DISTANCE);
        assertFalse(result.found());
        assertTrue(result.path().isEmpty());

        assertThrows(EntityNotFoundException.class,
                () -> aStar.find(graph, "UNKNOWN", "DHA", RouteObjective.SHORTEST_DISTANCE));
        assertThrows(IllegalArgumentException.class,
                () -> aStar.find(graph, "DHA", "DHA", RouteObjective.SHORTEST_DISTANCE));
    }

    @Test
    void trafficWeightedAStarAgreesWithDijkstra() {
        CityRoadGraph graph = sampleGraph();
        for (String source : List.of("GULBERG", "MODEL_TOWN", "DHA")) {
            for (String destination : List.of("JOHAR_TOWN", "SHAHDARA", "ANARKALI")) {
                RouteResult expected = dijkstra.find(
                        graph, source, destination, RouteObjective.LOWEST_TRAVEL_TIME, true);
                RouteResult actual = aStar.find(
                        graph, source, destination, RouteObjective.LOWEST_TRAVEL_TIME, true);
                assertEquals(expected.found(), actual.found());
                if (expected.found()) {
                    assertEquals(expected.totalCost(), actual.totalCost(), 1e-6);
                    assertValidPath(graph, actual);
                }
            }
        }
    }

    private static void assertValidPath(CityRoadGraph graph, RouteResult result) {
        assertEquals(result.sourceId(), result.path().get(0));
        assertEquals(result.destinationId(), result.path().get(result.path().size() - 1));
        assertEquals(result.path().size() - 1, result.roads().size());
        double distance = 0;
        int minutes = 0;
        for (int index = 0; index < result.roads().size(); index++) {
            CityRoadGraph.RoadEdge edge = result.roads().get(index);
            String from = result.path().get(index);
            String to = result.path().get(index + 1);
            assertTrue(edge.isActive(), "closed road used in route: " + edge.roadId());
            assertEquals(to, edge.destinationOf(from), "one-way or disconnected road used: " + edge.roadId());
            distance += edge.distanceKm();
            minutes += edge.travelTimeMinutes();
        }
        assertEquals(distance, result.totalDistanceKm(), 1e-6);
        assertEquals(minutes, result.totalTravelTimeMinutes());
    }
}
