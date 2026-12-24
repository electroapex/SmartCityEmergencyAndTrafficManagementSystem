package com.smartcity.algorithms;

import com.smartcity.common.exceptions.DuplicateEntityException;
import com.smartcity.common.exceptions.EntityNotFoundException;
import com.smartcity.domain.enums.CityArea;
import com.smartcity.domain.enums.RoadStatus;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CityRoadGraphTest {

    private static CityRoadGraph graphWithTwelveAreas() {
        CityRoadGraph graph = new CityRoadGraph();
        for (CityArea area : CityArea.values()) {
            graph.addVertex(area.name(), area.displayName());
        }
        return graph;
    }

    private static CityRoadGraph.RoadEdge edge(
            String id, CityArea from, CityArea to, RoadStatus status, boolean oneWay) {
        return new CityRoadGraph.RoadEdge(
                id, from.name(), to.name(), 5.2, 14, status, 1.25, oneWay);
    }

    @Test
    void registersTwelveAreasWithUniqueIdentifiers() {
        CityRoadGraph graph = graphWithTwelveAreas();

        assertEquals(12, graph.vertexCount());
        assertEquals(0, graph.edgeCount());
        assertEquals(0, graph.connectionCount());
        assertEquals(12, graph.vertices().stream().map(CityRoadGraph.Vertex::id).distinct().count());
        assertNotNull(graph.searchVertex("GULBERG").orElse(null));
        assertEquals("Model Town", graph.searchVertex("MODEL_TOWN").orElseThrow().displayName());
        assertTrue(graph.searchVertex("UNKNOWN").isEmpty());
        assertTrue(graph.validate().valid());
        assertThrows(DuplicateEntityException.class,
                () -> graph.addVertex("GULBERG", "Duplicate"));
        assertThrows(IllegalArgumentException.class,
                () -> graph.addVertex("X", "   "));
    }

    @Test
    void addsAndRemovesBidirectionalEdges() {
        CityRoadGraph graph = graphWithTwelveAreas();
        CityRoadGraph.RoadEdge road = edge("R-001", CityArea.GULBERG, CityArea.MODEL_TOWN,
                RoadStatus.OPEN, false);
        graph.addEdge(road);

        assertEquals(1, graph.edgeCount());
        assertEquals(2, graph.connectionCount());
        assertEquals(1, graph.getNeighbors("GULBERG").size());
        assertEquals("MODEL_TOWN", graph.getNeighbors("GULBERG").get(0).destinationOf("GULBERG"));
        assertEquals("GULBERG", graph.getNeighbors("MODEL_TOWN").get(0).destinationOf("MODEL_TOWN"));
        assertEquals(road, graph.searchEdge("R-001").orElseThrow());
        assertEquals(road, graph.searchEdge("MODEL_TOWN", "GULBERG", true).orElseThrow());
        assertTrue(graph.validate().valid());

        assertTrue(graph.removeEdge("R-001"));
        assertFalse(graph.removeEdge("R-001"));
        assertEquals(0, graph.edgeCount());
        assertEquals(0, graph.connectionCount());
        assertTrue(graph.getNeighbors("GULBERG").isEmpty());
        assertTrue(graph.validate().valid());
    }

    @Test
    void oneWayEdgesAreStoredOnlyAtTheirOrigin() {
        CityRoadGraph graph = graphWithTwelveAreas();
        graph.addEdge(edge("R-001", CityArea.GULBERG, CityArea.MODEL_TOWN, RoadStatus.OPEN, true));

        assertEquals(1, graph.connectionCount());
        assertEquals(1, graph.getNeighbors("GULBERG").size());
        assertTrue(graph.getNeighbors("MODEL_TOWN").isEmpty());
        assertTrue(graph.searchEdge("MODEL_TOWN", "GULBERG", false).isEmpty());
        assertTrue(graph.validate().valid());

        CityRoadGraph.TraversalResult directed = graph.bfs("MODEL_TOWN", true, true);
        assertEquals(Set.of("MODEL_TOWN"), directed.reachable());
        CityRoadGraph.TraversalResult undirected = graph.bfs("MODEL_TOWN", false, true);
        assertEquals(Set.of("MODEL_TOWN", "GULBERG"), undirected.reachable());
    }

    @Test
    void rejectsDuplicateEdgesAndInvalidRoadInformation() {
        CityRoadGraph graph = graphWithTwelveAreas();
        graph.addEdge(edge("R-001", CityArea.GULBERG, CityArea.MODEL_TOWN, RoadStatus.OPEN, false));

        assertThrows(DuplicateEntityException.class,
                () -> graph.addEdge(edge("R-001", CityArea.DHA, CityArea.CANTT, RoadStatus.OPEN, false)));
        assertThrows(DuplicateEntityException.class,
                () -> graph.addEdge(edge("R-002", CityArea.MODEL_TOWN, CityArea.GULBERG, RoadStatus.OPEN, true)));
        assertThrows(IllegalArgumentException.class,
                () -> graph.addEdge(edge("R-003", CityArea.GULBERG, CityArea.GULBERG, RoadStatus.OPEN, false)));
        assertThrows(EntityNotFoundException.class,
                () -> graph.addEdge(new CityRoadGraph.RoadEdge(
                        "R-004", "GULBERG", "ATOWN", 3.0, 10, RoadStatus.OPEN, null, false)));
        assertThrows(IllegalArgumentException.class,
                () -> graph.addEdge(new CityRoadGraph.RoadEdge(
                        "R-005", "GULBERG", "DHA", -1.0, 10, RoadStatus.OPEN, null, false)));
        assertThrows(IllegalArgumentException.class,
                () -> graph.addEdge(new CityRoadGraph.RoadEdge(
                        "R-006", "GULBERG", "DHA", 3.0, 0, RoadStatus.OPEN, null, false)));
        assertThrows(NullPointerException.class,
                () -> graph.addEdge(new CityRoadGraph.RoadEdge(
                        "R-007", "GULBERG", "DHA", 3.0, 10, null, null, false)));
        assertThrows(IllegalArgumentException.class,
                () -> graph.addEdge(new CityRoadGraph.RoadEdge(
                        "R-008", "GULBERG", "DHA", 3.0, 10, RoadStatus.OPEN, 0.0, false)));
        assertEquals(1, graph.edgeCount());
    }

    @Test
    void removesVertexTogetherWithAllIncidentEdges() {
        CityRoadGraph graph = graphWithTwelveAreas();
        graph.addEdge(edge("R-001", CityArea.GULBERG, CityArea.MODEL_TOWN, RoadStatus.OPEN, false));
        graph.addEdge(edge("R-002", CityArea.MODEL_TOWN, CityArea.JOHAR_TOWN, RoadStatus.OPEN, true));
        graph.addEdge(edge("R-003", CityArea.DHA, CityArea.CANTT, RoadStatus.OPEN, false));

        List<CityRoadGraph.RoadEdge> removed = graph.removeVertex("MODEL_TOWN");

        assertEquals(2, removed.size());
        assertEquals(11, graph.vertexCount());
        assertEquals(1, graph.edgeCount());
        assertEquals(2, graph.connectionCount());
        assertTrue(graph.searchVertex("MODEL_TOWN").isEmpty());
        assertTrue(graph.searchEdge("R-001").isEmpty());
        assertTrue(graph.searchEdge("R-002").isEmpty());
        assertTrue(graph.validate().valid());
        assertThrows(EntityNotFoundException.class, () -> graph.removeVertex("MODEL_TOWN"));
    }

    @Test
    void closedRoadsStayStoredButLeaveActiveRouting() {
        CityRoadGraph graph = graphWithTwelveAreas();
        CityRoadGraph.RoadEdge open = edge("R-001", CityArea.GULBERG, CityArea.MODEL_TOWN,
                RoadStatus.OPEN, false);
        graph.addEdge(open);

        CityRoadGraph.RoadEdge closed = graph.replaceEdge(open.withStatus(RoadStatus.CLOSED));

        assertEquals(1, graph.edgeCount());
        assertEquals(0, graph.activeRoadCount());
        assertEquals(1, graph.closedRoadCount());
        assertFalse(closed.isActive());
        assertTrue(graph.getNeighbors("GULBERG", true).isEmpty());
        assertEquals(1, graph.getNeighbors("GULBERG", false).size());
        assertEquals(Set.of("GULBERG"), graph.bfs("GULBERG", true, true).reachable());
        assertEquals(Set.of("GULBERG", "MODEL_TOWN"), graph.bfs("GULBERG", true, false).reachable());
        assertTrue(graph.displayAdjacencyList().stream().anyMatch(line -> line.contains("CLOSED")));
        assertTrue(graph.validate().valid());
    }

    @Test
    void bfsDfsAndConnectivityDistinguishDirectedFromUndirected() {
        CityRoadGraph graph = graphWithTwelveAreas();
        graph.addEdge(edge("R-001", CityArea.GULBERG, CityArea.MODEL_TOWN, RoadStatus.OPEN, false));
        graph.addEdge(edge("R-002", CityArea.MODEL_TOWN, CityArea.JOHAR_TOWN, RoadStatus.OPEN, true));
        graph.addEdge(edge("R-003", CityArea.JOHAR_TOWN, CityArea.GULBERG, RoadStatus.OPEN, false));

        // Directed strongly connected triangle among three areas, rest isolated.
        CityRoadGraph.ConnectivityReport report = graph.checkConnectivity(true);
        assertFalse(report.undirectedConnected());
        assertFalse(report.directedStronglyConnected());
        assertEquals(10, report.undirectedComponents().size());
        assertEquals(10, report.directedComponents().size());
        assertTrue(report.directedComponents().stream().anyMatch(group ->
                Set.copyOf(group).equals(Set.of("GULBERG", "MODEL_TOWN", "JOHAR_TOWN"))));

        // From Johar Town, one-way MODEL_TOWN -> JOHAR_TOWN prevents reaching Model Town directly,
        // but the bidirectional JOHAR_TOWN <-> GULBERG and GULBERG <-> MODEL_TOWN do reach it.
        CityRoadGraph.TraversalResult directedBfs = graph.bfs("JOHAR_TOWN", true, true);
        assertEquals(3, directedBfs.reachable().size());
        assertEquals(List.of("JOHAR_TOWN", "GULBERG", "MODEL_TOWN"), directedBfs.order());
        CityRoadGraph.TraversalResult directedDfs = graph.dfs("JOHAR_TOWN", true, true);
        assertEquals(3, directedDfs.reachable().size());
        assertEquals(directedBfs.reachable(), directedDfs.reachable());
        assertEquals(9, directedBfs.unreachable().size());
        assertEquals("BFS", directedBfs.algorithm());
        assertEquals("DFS", directedDfs.algorithm());
    }

    @Test
    void oneWayRoadCreatesAsymmetricReachability() {
        CityRoadGraph graph = graphWithTwelveAreas();
        graph.addEdge(edge("R-001", CityArea.GULBERG, CityArea.MODEL_TOWN, RoadStatus.OPEN, true));
        graph.addEdge(edge("R-002", CityArea.MODEL_TOWN, CityArea.JOHAR_TOWN, RoadStatus.OPEN, false));

        CityRoadGraph.TraversalResult directed = graph.bfs("JOHAR_TOWN", true, true);
        assertEquals(Set.of("JOHAR_TOWN", "MODEL_TOWN"), directed.reachable());

        CityRoadGraph.TraversalResult undirected = graph.bfs("JOHAR_TOWN", false, true);
        assertEquals(Set.of("JOHAR_TOWN", "MODEL_TOWN", "GULBERG"), undirected.reachable());

        CityRoadGraph.TraversalResult dfs = graph.dfs("JOHAR_TOWN", false, true);
        assertEquals(undirected.reachable(), dfs.reachable());
        assertTrue(graph.checkConnectivity(true).undirectedComponents().get(0).size() == 3);
        assertFalse(graph.checkConnectivity(true).directedStronglyConnected());
    }

    @Test
    void displayAdjacencyListRendersActualStoredData() {
        CityRoadGraph graph = graphWithTwelveAreas();
        graph.addEdge(edge("R-101", CityArea.GULBERG, CityArea.MODEL_TOWN, RoadStatus.OPEN, false));
        graph.addEdge(edge("R-102", CityArea.GULBERG, CityArea.CANTT, RoadStatus.CLOSED, true));

        List<String> lines = graph.displayAdjacencyList();

        assertTrue(lines.contains("Gulberg [GULBERG]:"));
        assertTrue(lines.stream().anyMatch(line -> line.contains("Model Town")
                && line.contains("5.2 km") && line.contains("14 min")
                && line.contains("OPEN") && line.contains("two-way ↔") && line.contains("R-101")));
        assertTrue(lines.stream().anyMatch(line -> line.contains("Cantt")
                && line.contains("CLOSED") && line.contains("one-way →") && line.contains("R-102")));
        assertTrue(lines.stream().anyMatch(line -> line.contains("Model Town [MODEL_TOWN]:")));
        assertFalse(lines.stream().anyMatch(line -> line.contains("R-103")));
        assertNull(graph.searchEdge("R-103").orElse(null));
    }

    @Test
    void graphFactoryAndValidationReportAnEmptyGraph() {
        CityRoadGraph graph = CityRoadGraph.of(List.of(), List.of());
        CityRoadGraph.ValidationResult validation = graph.validate();

        assertFalse(validation.valid());
        assertTrue(validation.issues().stream().anyMatch(issue -> issue.contains("no vertices")));
        assertTrue(graph.checkConnectivity().undirectedComponents().isEmpty());
        assertThrows(EntityNotFoundException.class, () -> graph.bfs("GULBERG"));
    }
}
