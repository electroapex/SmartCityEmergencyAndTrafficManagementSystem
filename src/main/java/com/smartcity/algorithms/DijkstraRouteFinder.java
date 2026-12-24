package com.smartcity.algorithms;

import com.smartcity.common.exceptions.EntityNotFoundException;

import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.ToDoubleFunction;

/**
 * Dijkstra's shortest-path algorithm over {@link CityRoadGraph}'s adjacency
 * lists, using the custom {@link BinaryMinHeap} instead of
 * {@code java.util.PriorityQueue}.
 *
 * <p>Only active roads are considered (closed roads are excluded), one-way
 * roads are honored, and edge cost is chosen consistently with the
 * {@link RouteObjective}. Complexity is O((V + C) log V) with V vertices and C
 * adjacency entries; space is O(V + C).</p>
 */
public final class DijkstraRouteFinder {

    private record State(String nodeId, double cost) {
    }

    public RouteResult find(
            CityRoadGraph graph,
            String sourceId,
            String destinationId,
            RouteObjective objective) {
        return find(graph, sourceId, destinationId, objective, objective.costFunction(false));
    }

    public RouteResult find(
            CityRoadGraph graph,
            String sourceId,
            String destinationId,
            RouteObjective objective,
            boolean trafficAware) {
        return find(graph, sourceId, destinationId, objective, objective.costFunction(trafficAware));
    }

    public RouteResult find(
            CityRoadGraph graph,
            String sourceId,
            String destinationId,
            RouteObjective objective,
            ToDoubleFunction<CityRoadGraph.RoadEdge> costFunction) {
        Objects.requireNonNull(graph, "graph");
        Objects.requireNonNull(objective, "objective");
        Objects.requireNonNull(costFunction, "costFunction");
        requireVertex(graph, sourceId);
        requireVertex(graph, destinationId);
        if (sourceId.equals(destinationId)) {
            throw new IllegalArgumentException("Starting and destination areas must be different.");
        }

        long startedAt = System.nanoTime();
        Map<String, Double> distance = new HashMap<>();
        Map<String, String> parent = new HashMap<>();
        Map<String, CityRoadGraph.RoadEdge> parentEdge = new HashMap<>();
        Set<String> settled = new HashSet<>();
        BinaryMinHeap<State> open = new BinaryMinHeap<>(
                Comparator.comparingDouble(State::cost).thenComparing(State::nodeId));

        distance.put(sourceId, 0.0);
        open.insert(new State(sourceId, 0.0));
        int visitedNodes = 0;
        int exploredEdges = 0;

        while (!open.isEmpty()) {
            State current = open.extractMin();
            if (settled.contains(current.nodeId())
                    || RoutePaths.isStale(distance.getOrDefault(current.nodeId(), Double.POSITIVE_INFINITY),
                            current.cost())) {
                continue;
            }
            settled.add(current.nodeId());
            visitedNodes++;
            if (current.nodeId().equals(destinationId)) {
                break;
            }
            for (CityRoadGraph.RoadEdge edge : graph.getNeighbors(current.nodeId(), true)) {
                exploredEdges++;
                String next = edge.destinationOf(current.nodeId());
                if (next == null || settled.contains(next)) {
                    continue;
                }
                double candidate = current.cost() + costFunction.applyAsDouble(edge);
                if (RoutePaths.improved(candidate,
                        distance.getOrDefault(next, Double.POSITIVE_INFINITY))) {
                    distance.put(next, candidate);
                    parent.put(next, current.nodeId());
                    parentEdge.put(next, edge);
                    open.insert(new State(next, candidate));
                }
            }
        }
        long elapsed = System.nanoTime() - startedAt;
        return RoutePaths.build(
                "Dijkstra",
                objective,
                sourceId,
                destinationId,
                parent,
                parentEdge,
                visitedNodes,
                exploredEdges,
                elapsed,
                "None (uninformed)",
                costFunction);
    }

    private static void requireVertex(CityRoadGraph graph, String areaId) {
        if (areaId == null || graph.searchVertex(areaId).isEmpty()) {
            throw new EntityNotFoundException(
                    "Area '" + areaId + "' is not registered in the road graph.");
        }
    }
}
