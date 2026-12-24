package com.smartcity.algorithms;

import com.smartcity.algorithms.AreaCoordinates.GeoPoint;

import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.function.Function;
import java.util.function.ToDoubleFunction;

/**
 * Admissible and consistent A* heuristic for the city road graph.
 *
 * <p>Model: {@code h(v) = s * greatCircleKm(v, goal)}, where {@code s} is the
 * minimum observed ratio {@code edgeCost(e) / greatCircleKm(e.from, e.to)} over
 * all active edges in the current graph. For every active edge {@code u -> v}
 * with cost {@code c}, the triangle inequality gives
 * {@code d(u, goal) <= d(u, v) + d(v, goal)}, and calibration gives
 * {@code s * d(u, v) <= c}. Therefore
 * {@code h(u) <= c + h(v)}, so the heuristic is consistent (and, with
 * {@code h(goal) = 0}, admissible) for both directed and undirected roads and
 * for either objective, including traffic-weighted costs.</p>
 *
 * <p>Limitations: area coordinates are approximate centroids rather than road
 * endpoints, and {@code s} is the cheapest edge ratio in the network. This
 * makes the bound safe but deliberately conservative, so A* can expand nearly
 * as many nodes as Dijkstra on some graphs. It is never tuned to a particular
 * query, and it never overestimates the remaining optimal cost.</p>
 */
public final class AStarHeuristic {

    private final String goalId;
    private final Map<String, GeoPoint> coordinates;
    private final double minCostPerKm;
    private final RouteObjective objective;
    private final String description;

    public AStarHeuristic(
            CityRoadGraph graph,
            String goalId,
            RouteObjective objective,
            boolean trafficAware) {
        this(graph, goalId, objective, objective.costFunction(trafficAware),
                AreaCoordinates::pointFor, trafficAware);
    }

    /** Constructor allowing explicit coordinates (used for synthetic graph tests). */
    public AStarHeuristic(
            CityRoadGraph graph,
            String goalId,
            RouteObjective objective,
            ToDoubleFunction<CityRoadGraph.RoadEdge> costFunction,
            Function<String, GeoPoint> coordinateLookup,
            boolean trafficAware) {
        Objects.requireNonNull(graph, "graph");
        this.goalId = Objects.requireNonNull(goalId, "goalId");
        this.objective = Objects.requireNonNull(objective, "objective");
        Objects.requireNonNull(costFunction, "costFunction");
        Objects.requireNonNull(coordinateLookup, "coordinateLookup");
        this.coordinates = new java.util.LinkedHashMap<>();
        for (CityRoadGraph.Vertex vertex : graph.vertices()) {
            GeoPoint point = coordinateLookup.apply(vertex.id());
            if (point == null) {
                this.coordinates.clear();
                break;
            }
            this.coordinates.put(vertex.id(), point);
        }
        if (this.coordinates.size() != graph.vertexCount() || !this.coordinates.containsKey(goalId)) {
            this.minCostPerKm = 0;
        } else {
            this.minCostPerKm = calibrate(graph, costFunction);
        }
        String unit = objective == RouteObjective.SHORTEST_DISTANCE ? "km" : "min";
        this.description = minCostPerKm == 0
                ? "Zero bound (no calibrated coordinates; A* reduces to Dijkstra)"
                : String.format(Locale.ROOT,
                        "Calibrated great-circle lower bound: %.4f %s/km × straight-line km%s",
                        minCostPerKm, unit,
                        trafficAware ? " (traffic-weighted edge costs)" : "");
    }

    /** Estimated remaining cost from {@code areaId} to the goal; never overestimates. */
    public double estimate(String areaId) {
        GeoPoint from = coordinates.get(areaId);
        GeoPoint goal = coordinates.get(goalId);
        if (from == null || goal == null) {
            return 0;
        }
        return minCostPerKm * AreaCoordinates.distanceKm(from, goal);
    }

    public double minCostPerKm() {
        return minCostPerKm;
    }

    public String description() {
        return description;
    }

    private double calibrate(CityRoadGraph graph, ToDoubleFunction<CityRoadGraph.RoadEdge> cost) {
        double minimum = Double.POSITIVE_INFINITY;
        for (CityRoadGraph.RoadEdge edge : graph.edges()) {
            if (!edge.isActive()) {
                continue;
            }
            double straight = AreaCoordinates.distanceKm(
                    coordinates.get(edge.fromId()), coordinates.get(edge.toId()));
            if (straight > 1e-9) {
                minimum = Math.min(minimum, cost.applyAsDouble(edge) / straight);
            }
        }
        return Double.isFinite(minimum) ? minimum : 0;
    }
}
