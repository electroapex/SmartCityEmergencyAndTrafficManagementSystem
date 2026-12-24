package com.smartcity.algorithms;

import java.util.Objects;
import java.util.function.ToDoubleFunction;

/**
 * The edge cost used when optimizing an emergency route.
 */
public enum RouteObjective {
    SHORTEST_DISTANCE("Shortest Distance"),
    LOWEST_TRAVEL_TIME("Lowest Estimated Travel Time");

    private final String label;

    RouteObjective(String label) {
        this.label = label;
    }

    public String label() {
        return label;
    }

    /** Positive edge cost in the units of this objective (km or minutes). */
    public double edgeCost(CityRoadGraph.RoadEdge edge) {
        Objects.requireNonNull(edge, "edge");
        return switch (this) {
            case SHORTEST_DISTANCE -> edge.distanceKm();
            case LOWEST_TRAVEL_TIME -> edge.travelTimeMinutes();
        };
    }

    /**
     * Cost function optionally scaled by each road's traffic weight. Both
     * Dijkstra and A* receive the exact same function for a given query.
     */
    public ToDoubleFunction<CityRoadGraph.RoadEdge> costFunction(boolean trafficAware) {
        if (!trafficAware) {
            return this::edgeCost;
        }
        return edge -> edgeCost(edge) * edge.trafficWeightOr(1.0);
    }
}
