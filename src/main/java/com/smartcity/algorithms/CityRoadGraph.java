package com.smartcity.algorithms;

import com.smartcity.common.exceptions.DuplicateEntityException;
import com.smartcity.common.exceptions.EntityNotFoundException;
import com.smartcity.common.utilities.DomainValidation;
import com.smartcity.domain.enums.RoadStatus;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.Comparator;
import java.util.Deque;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;

/**
 * Hand-built directed/mixed graph for Lahore's road network, stored strictly as
 * an adjacency list. No adjacency matrix and no third-party graph library is
 * used anywhere in this class.
 *
 * <p>Vertices are identified by stable area IDs (for example {@code GULBERG}).
 * A bidirectional road is stored in the adjacency lists of both endpoints;
 * a one-way road is stored only under its starting area. Traversal and
 * connectivity honor direction and road status: a {@link RoadStatus#CLOSED}
 * road remains in the stored graph but is excluded from active routing.</p>
 *
 * <p>For V vertices, E roads and C adjacency entries (two for a bidirectional
 * road, one for a one-way road): vertex/edge lookup is O(1) average, duplicate
 * route checks are O(E), insertion is O(E) worst case, removal is O(C), and
 * BFS, DFS, connectivity and validation are O(V + C). Space is O(V + C).</p>
 */
public final class CityRoadGraph {

    /** Unique area vertex with its presentation name. */
    public record Vertex(String id, String displayName) {
        public Vertex {
            id = DomainValidation.requireIdentifier(id, "areaId");
            displayName = DomainValidation.requireText(displayName, "displayName");
        }
    }

    /** One adjacency-list entry holding all road attributes required for routing. */
    public record RoadEdge(
            String roadId,
            String fromId,
            String toId,
            double distanceKm,
            int travelTimeMinutes,
            RoadStatus status,
            Double trafficWeight,
            boolean oneWay) {

        public RoadEdge {
            roadId = DomainValidation.requireIdentifier(roadId, "roadId");
            fromId = DomainValidation.requireIdentifier(fromId, "fromId");
            toId = DomainValidation.requireIdentifier(toId, "toId");
            if (fromId.equals(toId)) {
                throw new IllegalArgumentException("A road must connect two different areas");
            }
            distanceKm = DomainValidation.requirePositiveFinite(distanceKm, "distanceKm");
            travelTimeMinutes = DomainValidation.requirePositive(travelTimeMinutes, "travelTimeMinutes");
            status = Objects.requireNonNull(status, "status");
            if (trafficWeight != null) {
                trafficWeight = DomainValidation.requirePositiveFinite(trafficWeight, "trafficWeight");
            }
        }

        /** Closed roads are kept in storage but do not participate in active routing. */
        public boolean isActive() {
            return status != RoadStatus.CLOSED;
        }

        public boolean hasTrafficWeight() {
            return trafficWeight != null;
        }

        public double trafficWeightOr(double fallback) {
            return trafficWeight == null ? fallback : trafficWeight;
        }

        public boolean connects(String from, String to) {
            if (fromId.equals(from) && toId.equals(to)) {
                return true;
            }
            return !oneWay && toId.equals(from) && fromId.equals(to);
        }

        public String destinationOf(String originId) {
            if (fromId.equals(originId)) {
                return toId;
            }
            return !oneWay && toId.equals(originId) ? fromId : null;
        }

        public RoadEdge withStatus(RoadStatus newStatus) {
            return new RoadEdge(
                    roadId, fromId, toId, distanceKm, travelTimeMinutes,
                    newStatus, trafficWeight, oneWay);
        }

        public RoadEdge withMetrics(
                double newDistanceKm,
                int newTravelTimeMinutes,
                RoadStatus newStatus,
                Double newTrafficWeight) {
            return new RoadEdge(
                    roadId, fromId, toId, newDistanceKm, newTravelTimeMinutes,
                    newStatus, newTrafficWeight, oneWay);
        }
    }

    /** Result of a breadth-first or depth-first traversal. */
    public record TraversalResult(
            String startId,
            String algorithm,
            boolean directed,
            boolean activeOnly,
            List<String> order,
            Set<String> reachable,
            Set<String> unreachable) {

        public TraversalResult {
            startId = DomainValidation.requireIdentifier(startId, "startId");
            algorithm = DomainValidation.requireText(algorithm, "algorithm");
            order = List.copyOf(order);
            reachable = orderedCopy(reachable);
            unreachable = orderedCopy(unreachable);
        }

        private static Set<String> orderedCopy(Set<String> values) {
            return Collections.unmodifiableSet(new LinkedHashSet<>(values));
        }
    }

    /** Connectivity verdict for both directed and undirected interpretations. */
    public record ConnectivityReport(
            boolean undirectedConnected,
            boolean directedStronglyConnected,
            List<List<String>> undirectedComponents,
            List<List<String>> directedComponents) {

        public ConnectivityReport {
            undirectedComponents = List.copyOf(undirectedComponents);
            directedComponents = List.copyOf(directedComponents);
        }
    }

    /** Result of structural validation of the adjacency lists. */
    public record ValidationResult(boolean valid, List<String> issues) {
        public ValidationResult {
            issues = List.copyOf(issues);
        }
    }

    private final Map<String, Vertex> vertices = new LinkedHashMap<>();
    private final Map<String, List<RoadEdge>> adjacency = new LinkedHashMap<>();
    private final Map<String, RoadEdge> edgesById = new LinkedHashMap<>();

    public CityRoadGraph() {
    }

    /** Returns an independent copy suitable for in-memory simulation. */
    public CityRoadGraph copy() {
        return of(vertices(), edges());
    }

    /** Builds a graph from persisted vertices and edges, in insertion order. */
    public static CityRoadGraph of(Collection<Vertex> initialVertices, Collection<RoadEdge> initialEdges) {
        Objects.requireNonNull(initialVertices, "initialVertices");
        Objects.requireNonNull(initialEdges, "initialEdges");
        CityRoadGraph graph = new CityRoadGraph();
        for (Vertex vertex : initialVertices) {
            graph.addVertex(vertex);
        }
        for (RoadEdge edge : initialEdges) {
            graph.addEdge(edge);
        }
        return graph;
    }

    // ------------------------------------------------------------------
    // Vertex operations
    // ------------------------------------------------------------------

    public void addVertex(String id, String displayName) {
        addVertex(new Vertex(id, displayName));
    }

    public void addVertex(Vertex vertex) {
        Objects.requireNonNull(vertex, "vertex");
        if (vertices.containsKey(vertex.id())) {
            throw new DuplicateEntityException(
                    "Area '" + vertex.id() + "' is already registered in the road graph.");
        }
        vertices.put(vertex.id(), vertex);
        adjacency.put(vertex.id(), new ArrayList<>());
    }

    public Optional<Vertex> searchVertex(String id) {
        return id == null ? Optional.empty() : Optional.ofNullable(vertices.get(id));
    }

    /** Removes a vertex together with every edge incident to it. */
    public List<RoadEdge> removeVertex(String id) {
        requireVertex(id);
        List<RoadEdge> removed = new ArrayList<>();
        for (RoadEdge edge : new ArrayList<>(edgesById.values())) {
            if (edge.fromId().equals(id) || edge.toId().equals(id)) {
                removeEdgeUnchecked(edge.roadId());
                removed.add(edge);
            }
        }
        vertices.remove(id);
        adjacency.remove(id);
        return List.copyOf(removed);
    }

    public List<Vertex> vertices() {
        return List.copyOf(vertices.values());
    }

    public int vertexCount() {
        return vertices.size();
    }

    public String displayName(String areaId) {
        Vertex vertex = vertices.get(areaId);
        return vertex == null ? areaId : vertex.displayName();
    }

    // ------------------------------------------------------------------
    // Edge operations
    // ------------------------------------------------------------------

    public void addEdge(RoadEdge edge) {
        Objects.requireNonNull(edge, "edge");
        requireVertex(edge.fromId());
        requireVertex(edge.toId());
        if (edgesById.containsKey(edge.roadId())) {
            throw new DuplicateEntityException(
                    "Road '" + edge.roadId() + "' is already present in the road graph.");
        }
        for (RoadEdge existing : edgesById.values()) {
            if (existing.connects(edge.fromId(), edge.toId())) {
                throw new DuplicateEntityException(
                        "A road already connects " + displayName(edge.fromId())
                                + " and " + displayName(edge.toId())
                                + " in that direction (" + existing.roadId() + ").");
            }
        }
        insertEdge(edge);
    }

    public Optional<RoadEdge> searchEdge(String roadId) {
        return roadId == null ? Optional.empty() : Optional.ofNullable(edgesById.get(roadId));
    }

    /** Finds an edge between two areas in the given direction, optionally active only. */
    public Optional<RoadEdge> searchEdge(String fromId, String toId, boolean activeOnly) {
        for (RoadEdge edge : edgesById.values()) {
            if (edge.connects(fromId, toId) && (!activeOnly || edge.isActive())) {
                return Optional.of(edge);
            }
        }
        return Optional.empty();
    }

    public boolean removeEdge(String roadId) {
        return removeEdgeUnchecked(roadId);
    }

    /** Replaces an existing road's attributes without disturbing its identity or direction. */
    public RoadEdge replaceEdge(RoadEdge updated) {
        Objects.requireNonNull(updated, "updated");
        RoadEdge existing = edgesById.get(updated.roadId());
        if (existing == null) {
            throw new EntityNotFoundException("Road '" + updated.roadId() + "' was not found.");
        }
        if (!existing.fromId().equals(updated.fromId())
                || !existing.toId().equals(updated.toId())
                || existing.oneWay() != updated.oneWay()) {
            throw new IllegalArgumentException(
                    "A road's endpoints and direction cannot change during an update; remove and re-add it instead.");
        }
        removeEdgeUnchecked(updated.roadId());
        insertEdge(updated);
        return updated;
    }

    public List<RoadEdge> edges() {
        return List.copyOf(edgesById.values());
    }

    public int edgeCount() {
        return edgesById.size();
    }

    /** Number of adjacency-list entries: two for a bidirectional road, one for a one-way road. */
    public int connectionCount() {
        int count = 0;
        for (List<RoadEdge> list : adjacency.values()) {
            count += list.size();
        }
        return count;
    }

    public long activeRoadCount() {
        return edgesById.values().stream().filter(RoadEdge::isActive).count();
    }

    public long closedRoadCount() {
        return edgesById.values().stream().filter(edge -> !edge.isActive()).count();
    }

    /** Outgoing adjacency entries of one area, optionally restricted to active roads. */
    public List<RoadEdge> getNeighbors(String areaId, boolean activeOnly) {
        requireVertex(areaId);
        return adjacency.get(areaId).stream()
                .filter(edge -> !activeOnly || edge.isActive())
                .sorted(Comparator
                        .comparing((RoadEdge edge) -> displayName(edge.destinationOf(areaId)))
                        .thenComparing(RoadEdge::roadId))
                .toList();
    }

    public List<RoadEdge> getNeighbors(String areaId) {
        return getNeighbors(areaId, true);
    }

    // ------------------------------------------------------------------
    // Adjacency-list display and validation
    // ------------------------------------------------------------------

    /** Renders the actual stored adjacency lists in a structured, readable form. */
    public List<String> displayAdjacencyList() {
        List<String> lines = new ArrayList<>();
        lines.add("Adjacency list: " + vertexCount() + " areas, " + edgeCount() + " roads, "
                + connectionCount() + " stored connections");
        lines.add("Legend: [CLOSED] roads remain stored but are excluded from active routing");
        lines.add("        ↔ two-way road (stored at both ends)   → one-way road (stored once)");
        lines.add("");
        for (Vertex vertex : vertices.values()) {
            lines.add(vertex.displayName() + " [" + vertex.id() + "]:");
            List<RoadEdge> neighbors = getNeighbors(vertex.id(), false);
            if (neighbors.isEmpty()) {
                lines.add("  (no outgoing roads)");
            } else {
                for (RoadEdge edge : neighbors) {
                    String destination = edge.destinationOf(vertex.id());
                    lines.add("  " + Text.pad(displayName(destination), 14)
                            + " | " + String.format(Locale.ROOT, "%.1f km", edge.distanceKm())
                            + " | " + edge.travelTimeMinutes() + " min"
                            + " | " + edge.status().name()
                            + " | " + (edge.oneWay() ? "one-way →" : "two-way ↔")
                            + " | traffic " + (edge.hasTrafficWeight()
                                    ? String.format(Locale.ROOT, "%.2f", edge.trafficWeight())
                                    : "n/a")
                            + " | " + edge.roadId());
                }
            }
            lines.add("");
        }
        return List.copyOf(lines);
    }

    /** Checks structural integrity of vertices, edges and their adjacency entries. */
    public ValidationResult validate() {
        List<String> issues = new ArrayList<>();
        if (vertices.isEmpty()) {
            issues.add("Graph has no vertices.");
        }
        if (!adjacency.keySet().equals(vertices.keySet())) {
            issues.add("Adjacency keys do not match the registered vertex set.");
        }
        for (RoadEdge edge : edgesById.values()) {
            if (!vertices.containsKey(edge.fromId())) {
                issues.add("Road " + edge.roadId() + " starts at unknown area " + edge.fromId() + ".");
            }
            if (!vertices.containsKey(edge.toId())) {
                issues.add("Road " + edge.roadId() + " ends at unknown area " + edge.toId() + ".");
            }
            List<RoadEdge> outgoing = adjacency.getOrDefault(edge.fromId(), List.of());
            if (outgoing.stream().noneMatch(entry -> entry.roadId().equals(edge.roadId()))) {
                issues.add("Road " + edge.roadId() + " is missing from the adjacency list of "
                        + edge.fromId() + ".");
            }
            if (!edge.oneWay()) {
                List<RoadEdge> reverse = adjacency.getOrDefault(edge.toId(), List.of());
                if (reverse.stream().noneMatch(entry -> entry.roadId().equals(edge.roadId()))) {
                    issues.add("Bidirectional road " + edge.roadId() + " is missing from "
                            + edge.toId() + ".");
                }
            } else if (adjacency.getOrDefault(edge.toId(), List.of()).stream()
                    .anyMatch(entry -> entry.roadId().equals(edge.roadId()))) {
                issues.add("One-way road " + edge.roadId() + " was stored at its destination.");
            }
        }
        for (Map.Entry<String, List<RoadEdge>> entry : adjacency.entrySet()) {
            Set<String> seen = new LinkedHashSet<>();
            for (RoadEdge edge : entry.getValue()) {
                if (!seen.add(edge.roadId())) {
                    issues.add("Duplicate adjacency entry " + edge.roadId() + " at " + entry.getKey() + ".");
                }
                boolean expectedHere = edge.fromId().equals(entry.getKey())
                        || (!edge.oneWay() && edge.toId().equals(entry.getKey()));
                if (!expectedHere) {
                    issues.add("Adjacency entry " + edge.roadId() + " is in the wrong list at "
                            + entry.getKey() + ".");
                }
            }
        }
        return new ValidationResult(issues.isEmpty(), issues);
    }

    // ------------------------------------------------------------------
    // BFS, DFS and connectivity
    // ------------------------------------------------------------------

    public TraversalResult bfs(String startId) {
        return bfs(startId, true, true);
    }

    public TraversalResult bfs(String startId, boolean directed, boolean activeOnly) {
        return traverse(startId, "BFS", directed, activeOnly, false);
    }

    public TraversalResult dfs(String startId) {
        return dfs(startId, true, true);
    }

    public TraversalResult dfs(String startId, boolean directed, boolean activeOnly) {
        return traverse(startId, "DFS", directed, activeOnly, true);
    }

    public ConnectivityReport checkConnectivity() {
        return checkConnectivity(true);
    }

    public ConnectivityReport checkConnectivity(boolean activeOnly) {
        List<List<String>> undirected = components(false, activeOnly);
        List<List<String>> directed = components(true, activeOnly);
        return new ConnectivityReport(
                undirected.size() == 1,
                directed.size() == 1,
                undirected,
                directed);
    }

    /** Strongly connected components (directed) or connected components (undirected). */
    public List<List<String>> components(boolean directed, boolean activeOnly) {
        if (vertices.isEmpty()) {
            return List.of();
        }
        return directed
                ? stronglyConnectedComponents(activeOnly)
                : weaklyConnectedComponents(activeOnly);
    }

    private TraversalResult traverse(
            String startId, String algorithm, boolean directed, boolean activeOnly, boolean depthFirst) {
        requireVertex(startId);
        Set<String> reachable = new LinkedHashSet<>();
        List<String> order = new ArrayList<>();
        if (depthFirst) {
            Deque<String> stack = new ArrayDeque<>();
            stack.push(startId);
            while (!stack.isEmpty()) {
                String current = stack.pop();
                if (!reachable.add(current)) {
                    continue;
                }
                order.add(current);
                List<String> next = neighborsFrom(current, directed, activeOnly);
                for (int index = next.size() - 1; index >= 0; index--) {
                    if (!reachable.contains(next.get(index))) {
                        stack.push(next.get(index));
                    }
                }
            }
        } else {
            Deque<String> queue = new ArrayDeque<>();
            reachable.add(startId);
            queue.add(startId);
            while (!queue.isEmpty()) {
                String current = queue.poll();
                order.add(current);
                for (String next : neighborsFrom(current, directed, activeOnly)) {
                    if (reachable.add(next)) {
                        queue.add(next);
                    }
                }
            }
        }
        Set<String> unreachable = new LinkedHashSet<>(vertices.keySet());
        unreachable.removeAll(reachable);
        return new TraversalResult(startId, algorithm, directed, activeOnly, order, reachable, unreachable);
    }

    private List<String> neighborsFrom(String areaId, boolean directed, boolean activeOnly) {
        Set<String> destinations = new LinkedHashSet<>();
        for (RoadEdge edge : adjacency.getOrDefault(areaId, List.of())) {
            if (!activeOnly || edge.isActive()) {
                String destination = edge.destinationOf(areaId);
                if (destination != null) {
                    destinations.add(destination);
                }
            }
        }
        if (!directed) {
            for (RoadEdge edge : edgesById.values()) {
                if ((!activeOnly || edge.isActive()) && edge.toId().equals(areaId)) {
                    destinations.add(edge.fromId());
                }
            }
        }
        return new ArrayList<>(destinations);
    }

    private List<List<String>> weaklyConnectedComponents(boolean activeOnly) {
        Set<String> visited = new LinkedHashSet<>();
        List<List<String>> groups = new ArrayList<>();
        for (String vertex : vertices.keySet()) {
            if (visited.contains(vertex)) {
                continue;
            }
            TraversalResult reached = traverse(vertex, "BFS", false, activeOnly, false);
            visited.addAll(reached.reachable());
            groups.add(new ArrayList<>(reached.reachable()));
        }
        return List.copyOf(groups);
    }

    /** Kosaraju's algorithm using this graph's own DFS ordering and edge reversal. */
    private List<List<String>> stronglyConnectedComponents(boolean activeOnly) {
        Set<String> visited = new LinkedHashSet<>();
        Deque<String> finishOrder = new ArrayDeque<>();
        for (String vertex : vertices.keySet()) {
            if (!visited.contains(vertex)) {
                finishOrderDfs(vertex, visited, finishOrder, activeOnly);
            }
        }
        Map<String, List<String>> transposed = new LinkedHashMap<>();
        for (String vertex : vertices.keySet()) {
            transposed.put(vertex, new ArrayList<>());
        }
        for (RoadEdge edge : edgesById.values()) {
            if (!activeOnly || edge.isActive()) {
                transposed.get(edge.toId()).add(edge.fromId());
                if (!edge.oneWay()) {
                    transposed.get(edge.fromId()).add(edge.toId());
                }
            }
        }
        visited.clear();
        List<List<String>> groups = new ArrayList<>();
        while (!finishOrder.isEmpty()) {
            String vertex = finishOrder.pop();
            if (visited.contains(vertex)) {
                continue;
            }
            List<String> group = new ArrayList<>();
            Deque<String> stack = new ArrayDeque<>();
            stack.push(vertex);
            while (!stack.isEmpty()) {
                String current = stack.pop();
                if (!visited.add(current)) {
                    continue;
                }
                group.add(current);
                for (String previous : transposed.getOrDefault(current, List.of())) {
                    if (!visited.contains(previous)) {
                        stack.push(previous);
                    }
                }
            }
            groups.add(group);
        }
        return List.copyOf(groups);
    }

    private void finishOrderDfs(
            String vertex, Set<String> visited, Deque<String> finishOrder, boolean activeOnly) {
        visited.add(vertex);
        for (String next : neighborsFrom(vertex, true, activeOnly)) {
            if (!visited.contains(next)) {
                finishOrderDfs(next, visited, finishOrder, activeOnly);
            }
        }
        finishOrder.push(vertex);
    }

    // ------------------------------------------------------------------
    // Helpers
    // ------------------------------------------------------------------

    private void insertEdge(RoadEdge edge) {
        edgesById.put(edge.roadId(), edge);
        adjacency.get(edge.fromId()).add(edge);
        if (!edge.oneWay()) {
            adjacency.get(edge.toId()).add(edge);
        }
    }

    private boolean removeEdgeUnchecked(String roadId) {
        RoadEdge removed = edgesById.remove(roadId);
        if (removed == null) {
            return false;
        }
        adjacency.getOrDefault(removed.fromId(), List.of()).removeIf(edge -> edge.roadId().equals(roadId));
        adjacency.getOrDefault(removed.toId(), List.of()).removeIf(edge -> edge.roadId().equals(roadId));
        return true;
    }

    private void requireVertex(String id) {
        if (id == null || !vertices.containsKey(id)) {
            throw new EntityNotFoundException("Area '" + id + "' is not registered in the road graph.");
        }
    }

    /** Minimal fixed-width padding for the adjacency display without extra dependencies. */
    private static final class Text {
        private static String pad(String value, int width) {
            String text = value == null ? "" : value;
            return text.length() >= width ? text : text + " ".repeat(width - text.length());
        }
    }
}
