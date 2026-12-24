package com.smartcity.algorithms;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.ToDoubleFunction;

/** Shared path reconstruction for Dijkstra and A* results. */
final class RoutePaths {

    private static final double EPSILON = 1e-9;

    private RoutePaths() {
    }

    static RouteResult build(
            String algorithm,
            RouteObjective objective,
            String sourceId,
            String destinationId,
            Map<String, String> parent,
            Map<String, CityRoadGraph.RoadEdge> parentEdge,
            int visitedNodes,
            int exploredEdges,
            long executionNanos,
            String heuristicModel,
            ToDoubleFunction<CityRoadGraph.RoadEdge> costFunction) {
        if (!parent.containsKey(destinationId) && !sourceId.equals(destinationId)) {
            return RouteResult.unreachable(
                    algorithm, objective, sourceId, destinationId,
                    visitedNodes, exploredEdges, executionNanos, heuristicModel);
        }
        List<String> path = new ArrayList<>();
        List<CityRoadGraph.RoadEdge> roads = new ArrayList<>();
        Set<String> seen = new HashSet<>();
        String cursor = destinationId;
        while (cursor != null && seen.add(cursor)) {
            path.add(cursor);
            CityRoadGraph.RoadEdge edge = parentEdge.get(cursor);
            if (edge == null) {
                break;
            }
            roads.add(edge);
            cursor = parent.get(cursor);
        }
        if (!path.get(path.size() - 1).equals(sourceId)) {
            return RouteResult.unreachable(
                    algorithm, objective, sourceId, destinationId,
                    visitedNodes, exploredEdges, executionNanos, heuristicModel);
        }
        Collections.reverse(path);
        Collections.reverse(roads);

        double totalDistance = 0;
        int totalMinutes = 0;
        double totalCost = 0;
        for (CityRoadGraph.RoadEdge edge : roads) {
            totalDistance += edge.distanceKm();
            totalMinutes += edge.travelTimeMinutes();
            totalCost += costFunction.applyAsDouble(edge);
        }
        return new RouteResult(
                algorithm,
                objective,
                sourceId,
                destinationId,
                true,
                path,
                roads,
                round(totalDistance),
                totalMinutes,
                round(totalCost),
                visitedNodes,
                exploredEdges,
                executionNanos,
                heuristicModel,
                java.time.Instant.now());
    }

    static boolean improved(double candidate, double currentBest) {
        return candidate + EPSILON < currentBest;
    }

    static boolean isStale(double recorded, double popped) {
        return popped > recorded + EPSILON;
    }

    private static double round(double value) {
        return Math.round(value * 1_000_000.0) / 1_000_000.0;
    }
}
