package com.smartcity.services;

import com.smartcity.algorithms.AStarRouteFinder;
import com.smartcity.algorithms.CityRoadGraph;
import com.smartcity.algorithms.DijkstraRouteFinder;
import com.smartcity.algorithms.RouteAlgorithm;
import com.smartcity.algorithms.RouteObjective;
import com.smartcity.algorithms.RouteResult;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * Coordinates shortest-path queries, algorithm comparisons and session result
 * history on top of the live {@link CityRoadGraph} from {@link RoadService}.
 *
 * <p>Each query rebuilds the graph from the JSON repositories, so closed roads
 * are excluded and both algorithms evaluate the same network state and edge
 * costs. Route results are session-only; the graph and roads remain the source
 * of truth.</p>
 */
public final class RouteService {

    private static final int MAX_HISTORY = 50;

    public record RouteComparison(
            RouteResult dijkstra,
            RouteResult aStar,
            boolean sameOptimalCost,
            boolean bothFound) {
    }

    private final RoadService roads;
    private final DijkstraRouteFinder dijkstraFinder = new DijkstraRouteFinder();
    private final AStarRouteFinder aStarFinder = new AStarRouteFinder();
    private final List<RouteResult> history = new ArrayList<>();

    public RouteService(RoadService roads) {
        this.roads = Objects.requireNonNull(roads, "roads");
    }

    public CityRoadGraph graph() {
        return roads.graph();
    }

    /**
     * Runs a shortest-path algorithm on an explicit graph state without adding
     * the result to the session history. Used for planning, rerouting and
     * non-persistent simulation.
     */
    public RouteResult findOnGraph(
            CityRoadGraph graph,
            RouteAlgorithm algorithm,
            String sourceId,
            String destinationId,
            RouteObjective objective) {
        Objects.requireNonNull(graph, "graph");
        Objects.requireNonNull(algorithm, "algorithm");
        Objects.requireNonNull(objective, "objective");
        return switch (algorithm) {
            case DIJKSTRA -> dijkstraFinder.find(graph, sourceId, destinationId, objective);
            case ASTAR -> aStarFinder.find(graph, sourceId, destinationId, objective);
        };
    }

    public RouteResult find(
            RouteAlgorithm algorithm,
            String sourceId,
            String destinationId,
            RouteObjective objective) {
        return find(algorithm, sourceId, destinationId, objective, false);
    }

    public RouteResult find(
            RouteAlgorithm algorithm,
            String sourceId,
            String destinationId,
            RouteObjective objective,
            boolean trafficAware) {
        Objects.requireNonNull(algorithm, "algorithm");
        CityRoadGraph graph = roads.graph();
        RouteResult result = switch (algorithm) {
            case DIJKSTRA -> dijkstraFinder.find(
                    graph, sourceId, destinationId, objective, trafficAware);
            case ASTAR -> aStarFinder.find(
                    graph, sourceId, destinationId, objective, trafficAware);
        };
        remember(result);
        return result;
    }

    public RouteComparison compare(
            String sourceId,
            String destinationId,
            RouteObjective objective) {
        return compare(sourceId, destinationId, objective, false);
    }

    public RouteComparison compare(
            String sourceId,
            String destinationId,
            RouteObjective objective,
            boolean trafficAware) {
        CityRoadGraph graph = roads.graph();
        RouteResult dijkstra = dijkstraFinder.find(
                graph, sourceId, destinationId, objective, trafficAware);
        RouteResult aStar = aStarFinder.find(
                graph, sourceId, destinationId, objective, trafficAware);
        remember(dijkstra);
        remember(aStar);
        boolean bothFound = dijkstra.found() && aStar.found();
        boolean sameOptimalCost = dijkstra.found() == aStar.found()
                && (!bothFound || Math.abs(dijkstra.totalCost() - aStar.totalCost()) <= 1e-6);
        return new RouteComparison(dijkstra, aStar, sameOptimalCost, bothFound);
    }

    public List<RouteResult> history() {
        return List.copyOf(history);
    }

    public void clearHistory() {
        history.clear();
    }

    private void remember(RouteResult result) {
        history.add(0, result);
        if (history.size() > MAX_HISTORY) {
            history.subList(MAX_HISTORY, history.size()).clear();
        }
    }
}
