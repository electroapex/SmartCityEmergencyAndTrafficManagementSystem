package com.smartcity.algorithms;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.ToDoubleFunction;

/**
 * Trusted O(V^2) textbook Dijkstra used ONLY in tests to cross-check the
 * hand-built heap-based implementations.
 */
final class ReferenceShortestPath {

    private ReferenceShortestPath() {
    }

    static double cost(
            CityRoadGraph graph,
            String source,
            String target,
            ToDoubleFunction<CityRoadGraph.RoadEdge> weight) {
        Map<String, Double> dist = new HashMap<>();
        Set<String> visited = new HashSet<>();
        List<CityRoadGraph.Vertex> vertices = graph.vertices();
        for (CityRoadGraph.Vertex vertex : vertices) {
            dist.put(vertex.id(), Double.POSITIVE_INFINITY);
        }
        dist.put(source, 0.0);
        while (true) {
            String current = null;
            double best = Double.POSITIVE_INFINITY;
            for (CityRoadGraph.Vertex vertex : vertices) {
                double candidate = dist.get(vertex.id());
                if (!visited.contains(vertex.id()) && candidate < best) {
                    best = candidate;
                    current = vertex.id();
                }
            }
            if (current == null) {
                break;
            }
            visited.add(current);
            for (CityRoadGraph.RoadEdge edge : graph.getNeighbors(current, true)) {
                String next = edge.destinationOf(current);
                if (next != null) {
                    double relaxed = best + weight.applyAsDouble(edge);
                    if (relaxed < dist.get(next)) {
                        dist.put(next, relaxed);
                    }
                }
            }
        }
        return dist.getOrDefault(target, Double.POSITIVE_INFINITY);
    }
}
