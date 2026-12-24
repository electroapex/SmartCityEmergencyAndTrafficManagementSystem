package com.smartcity.algorithms;

import com.smartcity.common.exceptions.EntityNotFoundException;

import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Function;
import java.util.function.ToDoubleFunction;

/**
 * A* shortest-path search over {@link CityRoadGraph}'s adjacency lists using
 * the custom {@link BinaryMinHeap} for its open set.
 *
 * <p>Maintains g-score (actual cost from source), h-score (admissible and
 * consistent estimate from {@link AStarHeuristic}) and f-score = g + h, with
 * parent tracking for path reconstruction. Lazy decrease-key is used: a better
 * relaxation inserts a new state, and stale heap entries are ignored on pop.
 * Closed roads are excluded and one-way roads are honored. With a consistent
 * heuristic, A* returns the same optimal cost as Dijkstra in
 * O((V + C) log V) time and O(V + C) space.</p>
 */
public final class AStarRouteFinder {

    private record State(String nodeId, double fScore, double hScore, double gScore) {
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
        return find(graph, sourceId, destinationId, objective, costFunction, AreaCoordinates::pointFor);
    }

    /** Constructor allowing explicit coordinates for synthetic graphs in tests. */
    public RouteResult find(
            CityRoadGraph graph,
            String sourceId,
            String destinationId,
            RouteObjective objective,
            ToDoubleFunction<CityRoadGraph.RoadEdge> costFunction,
            Function<String, AreaCoordinates.GeoPoint> coordinateLookup) {
        Objects.requireNonNull(graph, "graph");
        Objects.requireNonNull(objective, "objective");
        Objects.requireNonNull(costFunction, "costFunction");
        requireVertex(graph, sourceId);
        requireVertex(graph, destinationId);
        if (sourceId.equals(destinationId)) {
            throw new IllegalArgumentException("Starting and destination areas must be different.");
        }

        long startedAt = System.nanoTime();
        AStarHeuristic heuristic = new AStarHeuristic(
                graph, destinationId, objective, costFunction, coordinateLookup, false);
        Map<String, Double> gScore = new HashMap<>();
        Map<String, String> parent = new HashMap<>();
        Map<String, CityRoadGraph.RoadEdge> parentEdge = new HashMap<>();
        Set<String> closed = new HashSet<>();
        BinaryMinHeap<State> open = new BinaryMinHeap<>(Comparator
                .comparingDouble(State::fScore)
                .thenComparingDouble(State::hScore)
                .thenComparing(State::nodeId));

        double sourceH = heuristic.estimate(sourceId);
        gScore.put(sourceId, 0.0);
        open.insert(new State(sourceId, sourceH, sourceH, 0.0));
        int visitedNodes = 0;
        int exploredEdges = 0;

        while (!open.isEmpty()) {
            State current = open.extractMin();
            if (closed.contains(current.nodeId())
                    || RoutePaths.isStale(
                            gScore.getOrDefault(current.nodeId(), Double.POSITIVE_INFINITY),
                            current.gScore())) {
                continue;
            }
            closed.add(current.nodeId());
            visitedNodes++;
            if (current.nodeId().equals(destinationId)) {
                break;
            }
            for (CityRoadGraph.RoadEdge edge : graph.getNeighbors(current.nodeId(), true)) {
                exploredEdges++;
                String next = edge.destinationOf(current.nodeId());
                if (next == null || closed.contains(next)) {
                    continue;
                }
                double tentativeG = current.gScore() + costFunction.applyAsDouble(edge);
                if (RoutePaths.improved(tentativeG,
                        gScore.getOrDefault(next, Double.POSITIVE_INFINITY))) {
                    gScore.put(next, tentativeG);
                    parent.put(next, current.nodeId());
                    parentEdge.put(next, edge);
                    double nextH = heuristic.estimate(next);
                    open.insert(new State(next, tentativeG + nextH, nextH, tentativeG));
                }
            }
        }
        long elapsed = System.nanoTime() - startedAt;
        return RoutePaths.build(
                "A*",
                objective,
                sourceId,
                destinationId,
                parent,
                parentEdge,
                visitedNodes,
                exploredEdges,
                elapsed,
                heuristic.description(),
                costFunction);
    }

    private static void requireVertex(CityRoadGraph graph, String areaId) {
        if (areaId == null || graph.searchVertex(areaId).isEmpty()) {
            throw new EntityNotFoundException(
                    "Area '" + areaId + "' is not registered in the road graph.");
        }
    }
}
