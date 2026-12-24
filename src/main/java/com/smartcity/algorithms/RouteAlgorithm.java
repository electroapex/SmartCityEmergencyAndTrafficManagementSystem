package com.smartcity.algorithms;

/**
 * Shortest-path algorithms available in the Route Optimization module.
 */
public enum RouteAlgorithm {
    DIJKSTRA("Dijkstra"),
    ASTAR("A*");

    private final String label;

    RouteAlgorithm(String label) {
        this.label = label;
    }

    public String label() {
        return label;
    }
}
