package com.smartcity.services;

import com.smartcity.algorithms.CityRoadGraph;
import com.smartcity.common.exceptions.DataAccessException;
import com.smartcity.common.exceptions.DuplicateEntityException;
import com.smartcity.common.exceptions.EntityNotFoundException;
import com.smartcity.common.utilities.SequentialIds;
import com.smartcity.domain.enums.CityArea;
import com.smartcity.domain.enums.RoadEvent;
import com.smartcity.domain.enums.RoadStatus;
import com.smartcity.domain.models.Road;
import com.smartcity.domain.models.RoadHistoryEntry;
import com.smartcity.persistence.json.AreaCatalogEntry;
import com.smartcity.persistence.json.StorageInitializer;
import com.smartcity.persistence.repositories.AreaRepository;
import com.smartcity.persistence.repositories.RoadHistoryRepository;
import com.smartcity.persistence.repositories.RoadRepository;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

/**
 * Road registration, closure management, history and adjacency-list graph
 * synchronization.
 *
 * <p>The JSON repositories remain the single source of truth. The
 * {@link CityRoadGraph} is rebuilt from the persisted area catalog and road
 * records on demand, so closures, updates and removals immediately affect
 * active routing and survive a restart.</p>
 */
public final class RoadService {

    private final RoadRepository repository;
    private final AreaRepository areas;
    private final RoadHistoryRepository history;

    /** Legacy constructor used by embedders and tests; uses canonical areas and in-memory history. */
    public RoadService(RoadRepository repository) {
        this(repository, new DefaultAreaRepository(), new DefaultHistoryRepository());
    }

    public RoadService(
            RoadRepository repository,
            AreaRepository areas,
            RoadHistoryRepository history) {
        this.repository = Objects.requireNonNull(repository, "repository");
        this.areas = Objects.requireNonNull(areas, "areas");
        this.history = Objects.requireNonNull(history, "history");
    }

    public List<AreaCatalogEntry> areas() {
        List<AreaCatalogEntry> stored = areas.findAll();
        return stored.isEmpty() ? StorageInitializer.areaCatalog() : stored;
    }

    public CityRoadGraph graph() {
        List<CityRoadGraph.Vertex> vertices = areas().stream()
                .map(area -> new CityRoadGraph.Vertex(area.id(), area.displayName()))
                .toList();
        List<CityRoadGraph.RoadEdge> edges = findAll().stream().map(RoadService::toEdge).toList();
        CityRoadGraph graph = CityRoadGraph.of(vertices, edges);
        CityRoadGraph.ValidationResult validation = graph.validate();
        if (!validation.valid()) {
            throw new DataAccessException(
                    "Road graph validation failed: " + String.join("; ", validation.issues()));
        }
        return graph;
    }

    public CityRoadGraph.ValidationResult validateGraph() {
        return graph().validate();
    }

    public List<String> adjacencyLines() {
        return graph().displayAdjacencyList();
    }

    public CityRoadGraph.ConnectivityReport connectivity(boolean activeOnly) {
        return graph().checkConnectivity(activeOnly);
    }

    public List<Road> findAll() {
        return repository.findAll();
    }

    public Optional<Road> findById(String id) {
        return repository.findById(id);
    }

    /** Preserves the original sequential-ID API while delegating to the graph-aware workflow. */
    public Road add(
            CityArea from,
            CityArea to,
            double distanceKm,
            int travelTimeMinutes,
            boolean oneWay,
            Double trafficWeight) {
        return addRoad(
                from, to, distanceKm, travelTimeMinutes, RoadStatus.OPEN,
                trafficWeight, oneWay, "Arterial", "");
    }

    public Road addRoad(
            CityArea from,
            CityArea to,
            double distanceKm,
            int travelTimeMinutes,
            RoadStatus status,
            Double trafficWeight,
            boolean oneWay,
            String roadType,
            String note) {
        Objects.requireNonNull(from, "from");
        Objects.requireNonNull(to, "to");
        if (from == to) {
            throw new IllegalArgumentException("Starting and destination areas must be different.");
        }
        CityRoadGraph current = graph();
        if (current.searchVertex(from.name()).isEmpty() || current.searchVertex(to.name()).isEmpty()) {
            throw new EntityNotFoundException("Both areas must be registered in the area catalog.");
        }
        String id = SequentialIds.next("R", findAll().stream().map(Road::roadId).toList(), 3);
        Road road = new Road(
                id, from, to, distanceKm, travelTimeMinutes, status, trafficWeight, oneWay);
        String type = roadType == null || roadType.isBlank() ? "Arterial" : roadType.trim();
        String details = buildNote(type + " road", note);
        ensureRouteAvailable(current, road);
        Road saved = repository.save(road);
        record(saved.roadId(), RoadEvent.CREATED, details);
        graph();
        return saved;
    }

    public Road update(
            String id,
            double distanceKm,
            int travelTimeMinutes,
            RoadStatus status,
            Double trafficWeight,
            String note) {
        Road existing = require(id);
        Road updated = new Road(
                existing.roadId(), existing.startArea(), existing.endArea(),
                distanceKm, travelTimeMinutes, status,
                trafficWeight, existing.oneWay());
        graph().replaceEdge(toEdge(updated));
        Road saved = repository.update(updated);
        String details = buildNote(
                "Distance " + String.format(java.util.Locale.ROOT, "%.2f", distanceKm)
                        + " km, time " + travelTimeMinutes + " min, status " + status.name(),
                note);
        record(saved.roadId(), RoadEvent.UPDATED, details);
        graph();
        return saved;
    }

    public Road close(String id) {
        return close(id, "");
    }

    public Road close(String id, String reason) {
        Road existing = require(id);
        if (existing.status() == RoadStatus.CLOSED) {
            return existing;
        }
        Road closed = existing.withStatus(RoadStatus.CLOSED);
        graph().replaceEdge(toEdge(closed));
        Road saved = repository.update(closed);
        record(saved.roadId(), RoadEvent.CLOSED, buildNote("Road closed to traffic", reason));
        graph();
        return saved;
    }

    public Road reopen(String id) {
        return reopen(id, "");
    }

    public Road reopen(String id, String note) {
        Road existing = require(id);
        if (existing.status() != RoadStatus.CLOSED) {
            return existing;
        }
        Road reopened = existing.withStatus(RoadStatus.OPEN);
        graph().replaceEdge(toEdge(reopened));
        Road saved = repository.update(reopened);
        record(saved.roadId(), RoadEvent.REOPENED, buildNote("Road reopened for traffic", note));
        graph();
        return saved;
    }

    public boolean remove(String id) {
        Road existing = require(id);
        graph().removeEdge(existing.roadId());
        boolean removed = repository.deleteById(id);
        if (removed) {
            record(id, RoadEvent.REMOVED, existing.startArea().displayName()
                    + " → " + existing.endArea().displayName() + " removed from network");
            graph();
        }
        return removed;
    }

    public List<RoadHistoryEntry> history() {
        return history.findAll().stream()
                .sorted(Comparator.comparing(RoadHistoryEntry::occurredAt).reversed()
                        .thenComparing(Comparator.comparing(RoadHistoryEntry::entryId).reversed()))
                .toList();
    }

    public List<RoadHistoryEntry> historyFor(String roadId) {
        return history.findByRoadId(roadId).stream()
                .sorted(Comparator.comparing(RoadHistoryEntry::occurredAt).reversed()
                        .thenComparing(Comparator.comparing(RoadHistoryEntry::entryId).reversed()))
                .toList();
    }

    public List<RoadHistoryEntry> closureHistory() {
        return history.findByEvents(List.of(RoadEvent.CLOSED, RoadEvent.REOPENED)).stream()
                .sorted(Comparator.comparing(RoadHistoryEntry::occurredAt).reversed()
                        .thenComparing(Comparator.comparing(RoadHistoryEntry::entryId).reversed()))
                .toList();
    }

    /** Latest change per road, newest first, used by the Road Network dashboard. */
    public List<RoadHistoryEntry> recentlyModified(int limit) {
        Map<String, RoadHistoryEntry> latest = new LinkedHashMap<>();
        for (RoadHistoryEntry entry : history()) {
            latest.putIfAbsent(entry.roadId(), entry);
        }
        return latest.values().stream().limit(Math.max(0, limit)).toList();
    }

    public NetworkSummary summary() {
        CityRoadGraph graph = graph();
        return new NetworkSummary(
                graph.vertexCount(),
                graph.edgeCount(),
                (int) graph.activeRoadCount(),
                (int) graph.closedRoadCount(),
                graph.connectionCount(),
                recentlyModified(3));
    }

    public record NetworkSummary(
            int totalAreas,
            int totalRoads,
            int activeRoads,
            int closedRoads,
            int totalConnections,
            List<RoadHistoryEntry> recentlyModified) {

        public NetworkSummary {
            recentlyModified = List.copyOf(recentlyModified);
        }
    }

    private Road require(String id) {
        return repository.findById(id)
                .orElseThrow(() -> new EntityNotFoundException("Road '" + id + "' was not found."));
    }

    private void ensureRouteAvailable(CityRoadGraph graph, Road road) {
        if (graph.searchEdge(road.roadId()).isPresent()) {
            throw new DuplicateEntityException("Road '" + road.roadId() + "' already exists.");
        }
        if (graph.searchEdge(road.startArea().name(), road.endArea().name(), false).isPresent()) {
            throw new DuplicateEntityException(
                    "A road already connects " + road.startArea().displayName()
                            + " and " + road.endArea().displayName() + " in that direction.");
        }
    }

    private void record(String roadId, RoadEvent event, String note) {
        String id = SequentialIds.next(
                "H", history.findAll().stream().map(RoadHistoryEntry::entryId).toList(), 6);
        history.save(new RoadHistoryEntry(id, roadId, event, Instant.now(), note));
    }

    private static String buildNote(String primary, String extra) {
        if (extra == null || extra.isBlank()) {
            return primary;
        }
        return primary + " — " + extra.trim();
    }

    private static CityRoadGraph.RoadEdge toEdge(Road road) {
        return new CityRoadGraph.RoadEdge(
                road.roadId(),
                road.startArea().name(),
                road.endArea().name(),
                road.distanceKm(),
                road.travelTimeMinutes(),
                road.status(),
                road.trafficWeight(),
                road.oneWay());
    }

    /** Canonical area catalog fallback when no area file has been seeded yet. */
    private static final class DefaultAreaRepository implements AreaRepository {
        @Override
        public AreaCatalogEntry save(AreaCatalogEntry entity) {
            throw new UnsupportedOperationException("The default area catalog is read-only.");
        }

        @Override
        public Optional<AreaCatalogEntry> findById(String id) {
            return findAll().stream().filter(area -> area.id().equals(id)).findFirst();
        }

        @Override
        public List<AreaCatalogEntry> findAll() {
            return StorageInitializer.areaCatalog();
        }

        @Override
        public AreaCatalogEntry update(AreaCatalogEntry entity) {
            throw new UnsupportedOperationException("The default area catalog is read-only.");
        }

        @Override
        public boolean deleteById(String id) {
            throw new UnsupportedOperationException("The default area catalog is read-only.");
        }

        @Override
        public boolean existsById(String id) {
            return findById(id).isPresent();
        }

        @Override
        public long count() {
            return findAll().size();
        }
    }

    /** In-memory history used only with the legacy one-argument constructor. */
    private static final class DefaultHistoryRepository implements RoadHistoryRepository {
        private final List<RoadHistoryEntry> entries = new ArrayList<>();

        @Override
        public RoadHistoryEntry save(RoadHistoryEntry entity) {
            entries.add(entity);
            return entity;
        }

        @Override
        public Optional<RoadHistoryEntry> findById(String id) {
            return entries.stream().filter(entry -> entry.entryId().equals(id)).findFirst();
        }

        @Override
        public List<RoadHistoryEntry> findAll() {
            return List.copyOf(entries);
        }

        @Override
        public RoadHistoryEntry update(RoadHistoryEntry entity) {
            for (int index = 0; index < entries.size(); index++) {
                if (entries.get(index).entryId().equals(entity.entryId())) {
                    entries.set(index, entity);
                    return entity;
                }
            }
            throw new EntityNotFoundException("History entry '" + entity.entryId() + "' was not found.");
        }

        @Override
        public boolean deleteById(String id) {
            return entries.removeIf(entry -> entry.entryId().equals(id));
        }

        @Override
        public boolean existsById(String id) {
            return findById(id).isPresent();
        }

        @Override
        public long count() {
            return entries.size();
        }

        @Override
        public List<RoadHistoryEntry> findByRoadId(String roadId) {
            return entries.stream().filter(entry -> entry.roadId().equals(roadId)).toList();
        }

        @Override
        public List<RoadHistoryEntry> findByEvents(List<RoadEvent> events) {
            return entries.stream().filter(entry -> events.contains(entry.event())).toList();
        }
    }
}
