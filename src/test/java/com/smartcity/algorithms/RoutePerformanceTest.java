package com.smartcity.algorithms;

import com.smartcity.algorithms.AreaCoordinates.GeoPoint;
import com.smartcity.domain.enums.RoadStatus;
import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.ToDoubleFunction;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Real, deterministic timing measurements on identically configured graphs of
 * increasing size. No hardcoded benchmark numbers or speed claims are used.
 */
class RoutePerformanceTest {

    private final DijkstraRouteFinder dijkstra = new DijkstraRouteFinder();
    private final AStarRouteFinder aStar = new AStarRouteFinder();

    @Test
    void comparesRealExecutionTimesAcrossGraphSizes() {
        System.out.println();
        System.out.println("Route algorithm benchmark (identical graphs, real System.nanoTime measurements):");
        System.out.printf("%-8s %-6s %-6s %12s %12s %10s %10s %14s %14s%n",
                "Size", "Nodes", "Edges", "Dijkstra ms", "A* ms", "D visited", "A* visited",
                "D dist km", "A* dist km");

        for (int side : List.of(2, 4, 6, 8)) {
            SyntheticGraph graph = grid(side, side);
            String source = graph.id(0, 0);
            String destination = graph.id(side - 1, side - 1);

            for (RouteObjective objective : RouteObjective.values()) {
                ToDoubleFunction<CityRoadGraph.RoadEdge> cost = objective.costFunction(false);
                RouteResult d = dijkstra.find(graph.graph, source, destination, objective, cost);
                RouteResult a = aStar.find(
                        graph.graph, source, destination, objective, cost, graph::point);

                assertTrue(d.found() && a.found());
                assertEquals(d.totalCost(), a.totalCost(), 1e-6,
                        () -> "cost mismatch on " + side + "x" + side + " " + objective);
                if (objective == RouteObjective.SHORTEST_DISTANCE) {
                    assertEquals(d.totalDistanceKm(), a.totalDistanceKm(), 1e-6);
                } else {
                    assertEquals(d.totalTravelTimeMinutes(), a.totalTravelTimeMinutes());
                }
                assertTrue(d.executionNanos() > 0);
                assertTrue(a.executionNanos() > 0);
                assertTrue(d.visitedNodes() <= graph.graph.vertexCount());
                assertTrue(a.visitedNodes() <= graph.graph.vertexCount());
                System.out.printf("%-8s %-6d %-6d %12.4f %12.4f %10d %10d %14.2f %14.2f%n",
                        side + "x" + side + "/" + objective.name().substring(0, 4),
                        graph.graph.vertexCount(), graph.graph.edgeCount(),
                        d.executionMillis(), a.executionMillis(),
                        d.visitedNodes(), a.visitedNodes(),
                        d.totalDistanceKm(), a.totalDistanceKm());
            }
        }
    }

    /** Deterministic grid graph with coordinates and moderately varied road costs. */
    private record SyntheticGraph(CityRoadGraph graph, Map<String, GeoPoint> points) {

        String id(int row, int col) {
            return String.format("G%02d%02d", row, col);
        }

        GeoPoint point(String id) {
            return points.get(id);
        }
    }

    private static SyntheticGraph grid(int rows, int cols) {
        CityRoadGraph graph = new CityRoadGraph();
        Map<String, GeoPoint> points = new HashMap<>();
        for (int row = 0; row < rows; row++) {
            for (int col = 0; col < cols; col++) {
                String id = String.format("G%02d%02d", row, col);
                graph.addVertex(id, "Area " + id);
                points.put(id, new GeoPoint(31.50 + row * 0.01, 74.30 + col * 0.01));
            }
        }
        int counter = 1;
        for (int row = 0; row < rows; row++) {
            for (int col = 0; col < cols; col++) {
                String from = String.format("G%02d%02d", row, col);
                if (col + 1 < cols) {
                    add(graph, String.format("R-%03d", counter++), from,
                            String.format("G%02d%02d", row, col + 1), 2.0 + (counter % 5) * 0.2,
                            6 + (counter % 4));
                }
                if (row + 1 < rows) {
                    add(graph, String.format("R-%03d", counter++), from,
                            String.format("G%02d%02d", row + 1, col), 2.0 + (counter % 5) * 0.2,
                            6 + (counter % 4));
                }
            }
        }
        return new SyntheticGraph(graph, points);
    }

    private static void add(
            CityRoadGraph graph, String id, String from, String to,
            double km, int minutes) {
        graph.addEdge(new CityRoadGraph.RoadEdge(
                id, from, to, km, minutes, RoadStatus.OPEN, null, false));
    }
}
