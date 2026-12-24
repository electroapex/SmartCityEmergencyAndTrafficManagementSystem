package com.smartcity.algorithms;

import java.time.Instant;
import java.util.List;
import java.util.Objects;

/**
 * Result of one shortest-path computation, including ordered areas, roads and
 * real execution metrics.
 */
public record RouteResult(
        String algorithm,
        RouteObjective objective,
        String sourceId,
        String destinationId,
        boolean found,
        List<String> path,
        List<CityRoadGraph.RoadEdge> roads,
        double totalDistanceKm,
        int totalTravelTimeMinutes,
        double totalCost,
        int visitedNodes,
        int exploredEdges,
        long executionNanos,
        String heuristicModel,
        Instant computedAt) {

    public RouteResult {
        algorithm = Objects.requireNonNull(algorithm, "algorithm");
        objective = Objects.requireNonNull(objective, "objective");
        sourceId = Objects.requireNonNull(sourceId, "sourceId");
        destinationId = Objects.requireNonNull(destinationId, "destinationId");
        path = List.copyOf(path);
        roads = List.copyOf(roads);
        heuristicModel = heuristicModel == null ? "" : heuristicModel;
        computedAt = Objects.requireNonNull(computedAt, "computedAt");
    }

    public static RouteResult unreachable(
            String algorithm,
            RouteObjective objective,
            String sourceId,
            String destinationId,
            int visitedNodes,
            int exploredEdges,
            long executionNanos,
            String heuristicModel) {
        return new RouteResult(
                algorithm, objective, sourceId, destinationId, false,
                List.of(), List.of(), 0, 0, 0,
                visitedNodes, exploredEdges, executionNanos, heuristicModel, Instant.now());
    }

    public double executionMillis() {
        return executionNanos / 1_000_000.0;
    }
}
