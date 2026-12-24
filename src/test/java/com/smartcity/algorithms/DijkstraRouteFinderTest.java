package com.smartcity.algorithms;

import com.smartcity.common.exceptions.EntityNotFoundException;
import com.smartcity.domain.enums.CityArea;
import com.smartcity.domain.enums.RoadStatus;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class DijkstraRouteFinderTest {

    private final DijkstraRouteFinder finder = new DijkstraRouteFinder();

    private static CityRoadGraph emptyGraph() {
        CityRoadGraph graph = new CityRoadGraph();
        for (CityArea area : CityArea.values()) {
            graph.addVertex(area.name(), area.displayName());
        }
        return graph;
    }

    private static void road(
            CityRoadGraph graph, String id, CityArea a, CityArea b,
            double km, int minutes, RoadStatus status, boolean oneWay, Double traffic) {
        graph.addEdge(new CityRoadGraph.RoadEdge(
                id, a.name(), b.name(), km, minutes, status, traffic, oneWay));
    }

    @Test
    void findsDirectRouteAndReconstructsRoads() {
        CityRoadGraph graph = emptyGraph();
        road(graph, "R-001", CityArea.GULBERG, CityArea.DHA, 10.0, 20,
                RoadStatus.OPEN, false, null);

        RouteResult result = finder.find(graph, "GULBERG", "DHA", RouteObjective.SHORTEST_DISTANCE);

        assertTrue(result.found());
        assertEquals(List.of("GULBERG", "DHA"), result.path());
        assertEquals(1, result.roads().size());
        assertEquals("R-001", result.roads().get(0).roadId());
        assertEquals(10.0, result.totalDistanceKm());
        assertEquals(20, result.totalTravelTimeMinutes());
        assertEquals(2, result.visitedNodes());
        assertEquals(1, result.exploredEdges());
        assertTrue(result.executionNanos() > 0);
        assertEquals(10.0, ReferenceShortestPath.cost(
                graph, "GULBERG", "DHA", RouteObjective.SHORTEST_DISTANCE::edgeCost));
    }

    @Test
    void choosesShortestRouteAccordingToObjective() {
        CityRoadGraph graph = emptyGraph();
        road(graph, "R-001", CityArea.GULBERG, CityArea.MODEL_TOWN, 2.0, 5,
                RoadStatus.OPEN, false, null);
        road(graph, "R-002", CityArea.MODEL_TOWN, CityArea.JOHAR_TOWN, 2.0, 5,
                RoadStatus.OPEN, false, null);
        road(graph, "R-003", CityArea.GULBERG, CityArea.GARDEN_TOWN, 1.0, 20,
                RoadStatus.OPEN, false, null);
        road(graph, "R-004", CityArea.GARDEN_TOWN, CityArea.JOHAR_TOWN, 1.0, 20,
                RoadStatus.OPEN, false, null);
        road(graph, "R-005", CityArea.GULBERG, CityArea.JOHAR_TOWN, 10.0, 3,
                RoadStatus.OPEN, false, null);

        RouteResult byDistance = finder.find(
                graph, "GULBERG", "JOHAR_TOWN", RouteObjective.SHORTEST_DISTANCE);
        assertEquals(List.of("GULBERG", "GARDEN_TOWN", "JOHAR_TOWN"), byDistance.path());
        assertEquals(2.0, byDistance.totalDistanceKm());
        assertEquals(40, byDistance.totalTravelTimeMinutes());
        assertEquals(2.0, ReferenceShortestPath.cost(
                graph, "GULBERG", "JOHAR_TOWN", RouteObjective.SHORTEST_DISTANCE::edgeCost));

        RouteResult byTime = finder.find(
                graph, "GULBERG", "JOHAR_TOWN", RouteObjective.LOWEST_TRAVEL_TIME);
        assertEquals(List.of("GULBERG", "JOHAR_TOWN"), byTime.path());
        assertEquals(10.0, byTime.totalDistanceKm());
        assertEquals(3, byTime.totalTravelTimeMinutes());
        assertEquals(3.0, ReferenceShortestPath.cost(
                graph, "GULBERG", "JOHAR_TOWN", RouteObjective.LOWEST_TRAVEL_TIME::edgeCost));
    }

    @Test
    void handlesEqualCostPathsDeterministically() {
        CityRoadGraph graph = emptyGraph();
        road(graph, "R-001", CityArea.GULBERG, CityArea.MODEL_TOWN, 3.0, 6,
                RoadStatus.OPEN, false, null);
        road(graph, "R-002", CityArea.MODEL_TOWN, CityArea.CANTT, 3.0, 6,
                RoadStatus.OPEN, false, null);
        road(graph, "R-003", CityArea.GULBERG, CityArea.GARDEN_TOWN, 3.0, 6,
                RoadStatus.OPEN, false, null);
        road(graph, "R-004", CityArea.GARDEN_TOWN, CityArea.CANTT, 3.0, 6,
                RoadStatus.OPEN, false, null);

        RouteResult result = finder.find(graph, "GULBERG", "CANTT", RouteObjective.SHORTEST_DISTANCE);

        assertTrue(result.found());
        assertEquals(6.0, result.totalDistanceKm());
        assertEquals(3, result.path().size());
        assertEquals("GULBERG", result.path().get(0));
        assertEquals("CANTT", result.path().get(2));
        assertEquals(6.0, ReferenceShortestPath.cost(
                graph, "GULBERG", "CANTT", RouteObjective.SHORTEST_DISTANCE::edgeCost));
    }

    @Test
    void reportsUnreachableDestination() {
        CityRoadGraph graph = emptyGraph();
        road(graph, "R-001", CityArea.GULBERG, CityArea.MODEL_TOWN, 3.0, 6,
                RoadStatus.OPEN, false, null);

        RouteResult result = finder.find(graph, "GULBERG", "ANARKALI", RouteObjective.SHORTEST_DISTANCE);

        assertFalse(result.found());
        assertTrue(result.path().isEmpty());
        assertTrue(result.roads().isEmpty());
        assertEquals(0.0, result.totalDistanceKm());
        assertTrue(result.visitedNodes() >= 2);
    }

    @Test
    void excludesClosedRoadsAndHonorsOneWayDirection() {
        CityRoadGraph graph = emptyGraph();
        road(graph, "R-001", CityArea.GULBERG, CityArea.DHA, 2.0, 4,
                RoadStatus.CLOSED, false, null);
        road(graph, "R-002", CityArea.GULBERG, CityArea.CANTT, 4.0, 8,
                RoadStatus.OPEN, false, null);
        road(graph, "R-003", CityArea.CANTT, CityArea.DHA, 4.0, 8,
                RoadStatus.OPEN, true, null);

        RouteResult result = finder.find(graph, "GULBERG", "DHA", RouteObjective.SHORTEST_DISTANCE);

        assertTrue(result.found());
        assertEquals(List.of("GULBERG", "CANTT", "DHA"), result.path());
        assertEquals(List.of("R-002", "R-003"),
                result.roads().stream().map(CityRoadGraph.RoadEdge::roadId).toList());
        assertEquals(8.0, result.totalDistanceKm());
        assertFalse(finder.find(graph, "DHA", "CANTT", RouteObjective.SHORTEST_DISTANCE).found());
    }

    @Test
    void supportsTrafficWeightedCosts() {
        CityRoadGraph graph = emptyGraph();
        road(graph, "R-001", CityArea.GULBERG, CityArea.MODEL_TOWN, 5.0, 10,
                RoadStatus.OPEN, false, 3.0);
        road(graph, "R-002", CityArea.GULBERG, CityArea.CANTT, 4.0, 12,
                RoadStatus.OPEN, false, 1.0);
        road(graph, "R-003", CityArea.CANTT, CityArea.MODEL_TOWN, 4.0, 12,
                RoadStatus.OPEN, false, 1.0);

        RouteResult result = finder.find(
                graph, "GULBERG", "MODEL_TOWN", RouteObjective.SHORTEST_DISTANCE, true);

        assertEquals(List.of("GULBERG", "CANTT", "MODEL_TOWN"), result.path());
        assertEquals(8.0, result.totalCost());
        assertEquals(8.0, ReferenceShortestPath.cost(
                graph, "GULBERG", "MODEL_TOWN", RouteObjective.SHORTEST_DISTANCE.costFunction(true)));
    }

    @Test
    void rejectsInvalidSourceAndDestination() {
        CityRoadGraph graph = emptyGraph();
        assertThrows(EntityNotFoundException.class, () -> finder.find(
                graph, "UNKNOWN", "DHA", RouteObjective.SHORTEST_DISTANCE));
        assertThrows(EntityNotFoundException.class, () -> finder.find(
                graph, "GULBERG", "UNKNOWN", RouteObjective.SHORTEST_DISTANCE));
        assertThrows(EntityNotFoundException.class, () -> finder.find(
                graph, null, "DHA", RouteObjective.SHORTEST_DISTANCE));
        assertThrows(IllegalArgumentException.class, () -> finder.find(
                graph, "GULBERG", "GULBERG", RouteObjective.SHORTEST_DISTANCE));
    }
}
