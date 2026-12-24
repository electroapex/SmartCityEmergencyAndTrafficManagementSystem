package com.smartcity.services;

import com.smartcity.algorithms.CityRoadGraph;
import com.smartcity.algorithms.RouteAlgorithm;
import com.smartcity.algorithms.RouteObjective;
import com.smartcity.algorithms.RouteResult;
import com.smartcity.common.exceptions.DomainRuleException;
import com.smartcity.common.exceptions.EntityNotFoundException;
import com.smartcity.common.utilities.SequentialIds;
import com.smartcity.domain.enums.CityArea;
import com.smartcity.domain.enums.EmergencyStatus;
import com.smartcity.domain.enums.JourneyStatus;
import com.smartcity.domain.enums.RoadStatus;
import com.smartcity.domain.models.AmbulanceJourney;
import com.smartcity.domain.models.EmergencyCall;
import com.smartcity.domain.models.Hospital;
import com.smartcity.domain.models.ReroutingEvent;
import com.smartcity.domain.models.Road;
import com.smartcity.persistence.repositories.AmbulanceJourneyRepository;
import com.smartcity.persistence.repositories.ReroutingHistoryRepository;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Supplier;

/**
 * Ambulance journey lifecycle, dynamic road closures, automatic rerouting and
 * simulation.
 *
 * <p>JSON repositories remain the source of truth. Every planned journey stores
 * its current route, algorithm and objective. Closing a road through
 * {@link #closeRoad(String, String)} updates the road graph, detects active
 * journeys using that road, recalculates their route with the assigned
 * algorithm and appends a {@link ReroutingEvent}. Simulation runs on an
 * independent graph copy and never writes to any repository.</p>
 */
public final class AmbulanceJourneyService {

    private final RoadService roads;
    private final RouteService routes;
    private final Supplier<EmergencyDispatchService> dispatches;
    private final Supplier<HospitalService> hospitals;
    private final AmbulanceJourneyRepository journeyRepository;
    private final ReroutingHistoryRepository historyRepository;
    private boolean reconciled;

    public AmbulanceJourneyService(
            RoadService roads,
            RouteService routes,
            EmergencyDispatchService dispatches,
            HospitalService hospitals,
            AmbulanceJourneyRepository journeyRepository,
            ReroutingHistoryRepository historyRepository) {
        this(roads, routes,
                () -> Objects.requireNonNull(dispatches, "dispatches"),
                () -> Objects.requireNonNull(hospitals, "hospitals"),
                journeyRepository, historyRepository);
    }

    /**
     * Lazy-dependency constructor used by the composition root so building the
     * command tree never reads unrelated data files. Startup reconciliation
     * happens on first service use.
     */
    public AmbulanceJourneyService(
            RoadService roads,
            RouteService routes,
            Supplier<EmergencyDispatchService> dispatches,
            Supplier<HospitalService> hospitals,
            AmbulanceJourneyRepository journeyRepository,
            ReroutingHistoryRepository historyRepository) {
        this.roads = Objects.requireNonNull(roads, "roads");
        this.routes = Objects.requireNonNull(routes, "routes");
        this.dispatches = Objects.requireNonNull(dispatches, "dispatches");
        this.hospitals = Objects.requireNonNull(hospitals, "hospitals");
        this.journeyRepository = Objects.requireNonNull(journeyRepository, "journeyRepository");
        this.historyRepository = Objects.requireNonNull(historyRepository, "historyRepository");
    }

    // ------------------------------------------------------------------
    // Journey lifecycle
    // ------------------------------------------------------------------

    public AmbulanceJourney planJourney(
            String emergencyCallId,
            CityArea startingArea,
            String hospitalId,
            RouteAlgorithm algorithm,
            RouteObjective objective) {
        Objects.requireNonNull(startingArea, "startingArea");
        Objects.requireNonNull(algorithm, "algorithm");
        Objects.requireNonNull(objective, "objective");
        ensureReconciled();
        EmergencyDispatchService dispatchService = dispatches.get();
        HospitalService hospitalService = hospitals.get();
        EmergencyCall call = dispatchService.findById(emergencyCallId)
                .orElseThrow(() -> new EntityNotFoundException(
                        "Emergency '" + emergencyCallId + "' was not found."));
        if (call.status().isTerminal()) {
            throw new DomainRuleException(
                    "Cannot plan a journey for emergency '" + emergencyCallId
                            + "' because it is " + call.status() + ".");
        }
        if (journeyRepository.findByEmergencyCallId(emergencyCallId).stream()
                .anyMatch(AmbulanceJourney::isActive)) {
            throw new DomainRuleException(
                    "Emergency '" + emergencyCallId + "' already has an active ambulance journey.");
        }
        Hospital hospital = hospitalService.findHospital(hospitalId)
                .orElseThrow(() -> new EntityNotFoundException(
                        "Hospital '" + hospitalId + "' was not found."));
        if (startingArea == hospital.area()) {
            throw new DomainRuleException(
                    "Starting area and destination hospital area must be different.");
        }
        RouteResult route = routes.findOnGraph(
                roads.graph(), algorithm, startingArea.name(), hospital.area().name(), objective);
        if (!route.found()) {
            throw new DomainRuleException(
                    "Destination hospital '" + hospital.name() + "' in "
                            + hospital.area().displayName()
                            + " is currently unreachable from " + startingArea.displayName() + ".");
        }
        if (call.status() == EmergencyStatus.PENDING) {
            dispatchService.dispatchCall(emergencyCallId);
        }

        Instant now = Instant.now();
        String id = SequentialIds.next(
                "J", journeyRepository.findAll().stream().map(AmbulanceJourney::journeyId).toList(), 3);
        Instant eta = now.plusSeconds(route.totalTravelTimeMinutes() * 60L);
        AmbulanceJourney journey = new AmbulanceJourney(
                id,
                emergencyCallId,
                startingArea,
                hospital.hospitalId(),
                hospital.name(),
                hospital.area(),
                startingArea,
                route.path(),
                AmbulanceJourney.roadIdsOf(route),
                algorithm,
                objective,
                JourneyStatus.PLANNED,
                route.totalDistanceKm(),
                route.totalTravelTimeMinutes(),
                eta,
                now,
                now);
        return journeyRepository.save(journey);
    }

    public AmbulanceJourney startJourney(String journeyId) {
        ensureReconciled();
        AmbulanceJourney journey = requireJourney(journeyId);
        if (journey.status() == JourneyStatus.IN_PROGRESS) {
            return journey;
        }
        if (journey.status() == JourneyStatus.REROUTING) {
            throw new DomainRuleException(
                    "Journey '" + journeyId + "' has no available route; wait for a road to reopen.");
        }
        if (journey.status().isTerminal()) {
            throw new DomainRuleException(
                    "Journey '" + journeyId + "' is already " + journey.status() + ".");
        }
        return journeyRepository.update(
                journey.withStatus(JourneyStatus.IN_PROGRESS, Instant.now()));
    }

    public AmbulanceJourney completeJourney(String journeyId) {
        ensureReconciled();
        AmbulanceJourney journey = requireJourney(journeyId);
        if (journey.status() == JourneyStatus.COMPLETED) {
            return journey;
        }
        if (journey.status().isTerminal()) {
            throw new DomainRuleException(
                    "Journey '" + journeyId + "' is already " + journey.status() + ".");
        }
        return journeyRepository.update(
                journey.withStatus(JourneyStatus.COMPLETED, Instant.now()));
    }

    public AmbulanceJourney cancelJourney(String journeyId) {
        ensureReconciled();
        AmbulanceJourney journey = requireJourney(journeyId);
        if (journey.status() == JourneyStatus.CANCELLED) {
            return journey;
        }
        if (journey.status().isTerminal()) {
            throw new DomainRuleException(
                    "Journey '" + journeyId + "' is already " + journey.status() + ".");
        }
        return journeyRepository.update(
                journey.withStatus(JourneyStatus.CANCELLED, Instant.now()));
    }

    public List<AmbulanceJourney> findAll() {
        ensureReconciled();
        return journeyRepository.findAll().stream()
                .sorted(Comparator.comparing(AmbulanceJourney::journeyId))
                .toList();
    }

    public Optional<AmbulanceJourney> findById(String journeyId) {
        ensureReconciled();
        return journeyRepository.findById(journeyId);
    }

    public List<AmbulanceJourney> activeJourneys() {
        ensureReconciled();
        return findAll().stream().filter(AmbulanceJourney::isActive).toList();
    }

    public List<AmbulanceJourney> affectedByRoad(String roadId) {
        ensureReconciled();
        Objects.requireNonNull(roadId, "roadId");
        return activeJourneys().stream()
                .filter(journey -> journey.currentRoadIds().contains(roadId))
                .toList();
    }

    /**
     * Active journeys whose route currently uses an unavailable road or whose
     * route is empty while waiting in {@link JourneyStatus#REROUTING}.
     */
    public List<AmbulanceJourney> currentlyAffectedJourneys() {
        ensureReconciled();
        CityRoadGraph graph = roads.graph();
        return activeJourneys().stream()
                .filter(journey -> journey.unreachable()
                        || journey.currentRoadIds().stream().anyMatch(roadId -> graph.searchEdge(roadId)
                                .map(edge -> !edge.isActive())
                                .orElse(true)))
                .toList();
    }

    // ------------------------------------------------------------------
    // Dynamic closures, reopening and rerouting
    // ------------------------------------------------------------------

    public record RerouteOutcome(
            AmbulanceJourney journey,
            ReroutingEvent event,
            RouteResult routeResult) {

        public boolean alternativeFound() {
            return routeResult.found();
        }
    }

    public record ClosureOutcome(
            Road road,
            boolean alreadyClosed,
            List<RerouteOutcome> reroutes) {

        public ClosureOutcome {
            reroutes = List.copyOf(reroutes);
        }

        public int affectedJourneys() {
            return reroutes.size();
        }

        public long reroutedJourneys() {
            return reroutes.stream().filter(RerouteOutcome::alternativeFound).count();
        }

        public long unreachableJourneys() {
            return reroutes.stream().filter(outcome -> !outcome.alternativeFound()).count();
        }
    }

    public record ReopenOutcome(
            Road road,
            boolean alreadyOpen,
            List<RerouteOutcome> restored,
            List<AmbulanceJourney> stillUnreachable) {

        public ReopenOutcome {
            restored = List.copyOf(restored);
            stillUnreachable = List.copyOf(stillUnreachable);
        }
    }

    public record RoadUpdateOutcome(
            Road road,
            List<RerouteOutcome> reroutes,
            List<RerouteOutcome> restored,
            List<AmbulanceJourney> stillUnreachable) {

        public RoadUpdateOutcome {
            reroutes = List.copyOf(reroutes);
            restored = List.copyOf(restored);
            stillUnreachable = List.copyOf(stillUnreachable);
        }
    }

    /**
     * Closes a road, detects active journeys whose route contains it and
     * automatically recalculates their routes with each journey's assigned
     * algorithm and objective.
     */
    public ClosureOutcome closeRoad(String roadId, String reason) {
        ensureReconciled();
        Road road = roads.findById(roadId)
                .orElseThrow(() -> new EntityNotFoundException(
                        "Road '" + roadId + "' was not found."));
        if (road.status() == RoadStatus.CLOSED) {
            return new ClosureOutcome(road, true, List.of());
        }
        String cleanReason = reason == null ? "" : reason.trim();
        List<AmbulanceJourney> affected = affectedByRoad(roadId);
        Road closed = roads.close(roadId, cleanReason);
        Instant now = Instant.now();
        String eventReason = "Road " + roadId + " closed"
                + (cleanReason.isEmpty() ? "" : " — " + cleanReason);
        List<RerouteOutcome> outcomes = new ArrayList<>();
        for (AmbulanceJourney journey : affected) {
            outcomes.add(reroute(journey, roadId, eventReason, now));
        }
        return new ClosureOutcome(closed, false, outcomes);
    }

    /**
     * Reopens a closed road. Journeys left unreachable in
     * {@link JourneyStatus#REROUTING} are recalculated and restored when an
     * active route becomes available again.
     */
    public ReopenOutcome reopenRoad(String roadId, String note) {
        ensureReconciled();
        Road road = roads.findById(roadId)
                .orElseThrow(() -> new EntityNotFoundException(
                        "Road '" + roadId + "' was not found."));
        if (road.status() != RoadStatus.CLOSED) {
            return new ReopenOutcome(road, true, List.of(), List.of());
        }
        Road reopened = roads.reopen(roadId, note);
        StrandedRecovery recovery = restoreStranded(
                "Road " + roadId + " reopened — route restored",
                roadId,
                Instant.now());
        return new ReopenOutcome(reopened, false, recovery.restored(), recovery.stillUnreachable());
    }

    /**
     * Updates road metrics/status through the road service and keeps journeys
     * consistent: a transition to CLOSED triggers rerouting of affected active
     * journeys, while reopening restores stranded journeys when possible.
     */
    public RoadUpdateOutcome updateRoad(
            String roadId,
            double distanceKm,
            int travelTimeMinutes,
            RoadStatus newStatus,
            Double trafficWeight,
            String note) {
        ensureReconciled();
        Road existing = roads.findById(roadId)
                .orElseThrow(() -> new EntityNotFoundException(
                        "Road '" + roadId + "' was not found."));
        boolean closing = existing.status() != RoadStatus.CLOSED && newStatus == RoadStatus.CLOSED;
        boolean reopening = existing.status() == RoadStatus.CLOSED && newStatus != RoadStatus.CLOSED;
        List<AmbulanceJourney> affected = closing ? affectedByRoad(roadId) : List.of();
        Road updated = roads.update(
                roadId, distanceKm, travelTimeMinutes, newStatus, trafficWeight, note);
        Instant now = Instant.now();
        List<RerouteOutcome> reroutes = new ArrayList<>();
        if (closing) {
            String reason = "Road " + roadId + " status changed to CLOSED"
                    + (note == null || note.isBlank() ? "" : " — " + note.trim());
            for (AmbulanceJourney journey : affected) {
                reroutes.add(reroute(journey, roadId, reason, now));
            }
        }
        List<RerouteOutcome> restored = List.of();
        List<AmbulanceJourney> stillUnreachable = List.of();
        if (reopening) {
            StrandedRecovery recovery = restoreStranded(
                    "Road " + roadId + " status changed to " + newStatus.name()
                            + " — route restored",
                    roadId,
                    now);
            restored = recovery.restored();
            stillUnreachable = recovery.stillUnreachable();
        }
        return new RoadUpdateOutcome(updated, reroutes, restored, stillUnreachable);
    }

    private record StrandedRecovery(
            List<RerouteOutcome> restored,
            List<AmbulanceJourney> stillUnreachable) {
    }

    private StrandedRecovery restoreStranded(
            String reason, String responsibleRoadId, Instant now) {
        List<RerouteOutcome> restored = new ArrayList<>();
        List<AmbulanceJourney> stillUnreachable = new ArrayList<>();
        CityRoadGraph graph = roads.graph();
        for (AmbulanceJourney journey : activeJourneys()) {
            if (!journey.unreachable()) {
                continue;
            }
            RouteResult route = calculateRoute(journey, graph);
            if (route.found()) {
                AmbulanceJourney updated = journey.withRoute(route, JourneyStatus.IN_PROGRESS, now);
                journeyRepository.update(updated);
                ReroutingEvent event = recordEvent(
                        journey,
                        route,
                        reason,
                        responsibleRoadId,
                        now,
                        "Route restored after reopening");
                restored.add(new RerouteOutcome(updated, event, route));
            } else {
                stillUnreachable.add(journey);
            }
        }
        return new StrandedRecovery(List.copyOf(restored), List.copyOf(stillUnreachable));
    }

    // ------------------------------------------------------------------
    // Rerouting history
    // ------------------------------------------------------------------

    public record ReroutingFilter(
            String journeyId,
            Boolean successful,
            RouteAlgorithm algorithm,
            String roadId) {

        public static ReroutingFilter all() {
            return new ReroutingFilter(null, null, null, null);
        }

        public String description() {
            List<String> parts = new ArrayList<>();
            parts.add(journeyId == null || journeyId.isBlank() ? "All journeys" : "Journey " + journeyId);
            parts.add(successful == null
                    ? "All outcomes"
                    : successful ? "Route found" : "Unreachable");
            parts.add(algorithm == null ? "All algorithms" : algorithm.label());
            parts.add(roadId == null || roadId.isBlank() ? "All roads" : "Road " + roadId);
            return String.join(" · ", parts);
        }
    }

    public List<ReroutingEvent> reroutingHistory() {
        ensureReconciled();
        return sortedEvents(historyRepository.findAll());
    }

    public List<ReroutingEvent> reroutingHistory(ReroutingFilter filter) {
        ensureReconciled();
        Objects.requireNonNull(filter, "filter");
        String journey = blankToNull(filter.journeyId());
        String road = blankToNull(filter.roadId());
        return sortedEvents(historyRepository.findAll().stream()
                .filter(event -> journey == null || event.journeyId().equals(journey))
                .filter(event -> filter.successful() == null
                        || event.successful() == filter.successful())
                .filter(event -> filter.algorithm() == null
                        || event.algorithm() == filter.algorithm())
                .filter(event -> road == null || event.responsibleRoadId().equals(road))
                .toList());
    }

    public List<ReroutingEvent> historyForJourney(String journeyId) {
        ensureReconciled();
        Objects.requireNonNull(journeyId, "journeyId");
        return sortedEvents(historyRepository.findByJourneyId(journeyId));
    }

    // ------------------------------------------------------------------
    // Simulation (no persistence)
    // ------------------------------------------------------------------

    public record SimulationResult(
            AmbulanceJourney journey,
            String responsibleRoadId,
            String reason,
            List<String> previousRoute,
            List<String> previousRoadIds,
            double previousDistanceKm,
            int previousTravelTimeMinutes,
            RouteResult simulatedResult,
            Instant simulatedAt) {

        public SimulationResult {
            Objects.requireNonNull(journey, "journey");
            Objects.requireNonNull(responsibleRoadId, "responsibleRoadId");
            previousRoute = List.copyOf(previousRoute);
            previousRoadIds = List.copyOf(previousRoadIds);
            Objects.requireNonNull(simulatedResult, "simulatedResult");
            Objects.requireNonNull(simulatedAt, "simulatedAt");
        }

        public boolean alternativeFound() {
            return simulatedResult.found();
        }
    }

    /**
     * Simulates closing a road on a journey's current route using an independent
     * in-memory graph copy. Nothing is written to roads, journeys or history.
     */
    public SimulationResult simulateClosure(String journeyId, String roadId, String reason) {
        ensureReconciled();
        Objects.requireNonNull(roadId, "roadId");
        AmbulanceJourney journey = requireJourney(journeyId);
        if (!journey.isActive()) {
            throw new DomainRuleException(
                    "Only active journeys can be simulated; journey '" + journeyId
                            + "' is " + journey.status() + ".");
        }
        if (!journey.currentRoadIds().contains(roadId)) {
            throw new IllegalArgumentException(
                    "Road '" + roadId + "' is not on the current route of journey '" + journeyId + "'.");
        }
        CityRoadGraph simulatedGraph = roads.graph().copy();
        CityRoadGraph.RoadEdge edge = simulatedGraph.searchEdge(roadId)
                .orElseThrow(() -> new EntityNotFoundException(
                        "Road '" + roadId + "' does not exist in the current road graph."));
        if (!edge.isActive()) {
            throw new DomainRuleException("Road '" + roadId + "' is already closed.");
        }
        simulatedGraph.replaceEdge(edge.withStatus(RoadStatus.CLOSED));
        RouteResult result = routes.findOnGraph(
                simulatedGraph,
                journey.assignedAlgorithm(),
                journey.currentArea().name(),
                journey.destinationArea().name(),
                journey.objective());
        return new SimulationResult(
                journey,
                roadId,
                reason == null ? "" : reason.trim(),
                journey.currentRoute(),
                journey.currentRoadIds(),
                journey.totalDistanceKm(),
                journey.totalTravelTimeMinutes(),
                result,
                Instant.now());
    }

    // ------------------------------------------------------------------
    // Startup recovery and helpers
    // ------------------------------------------------------------------

    private void ensureReconciled() {
        if (reconciled) {
            return;
        }
        reconciled = true;
        reconcileActiveJourneys();
    }

    private void reconcileActiveJourneys() {
        CityRoadGraph graph = roads.graph();
        Instant now = Instant.now();
        for (AmbulanceJourney journey : activeJourneys()) {
            if (journey.currentRoute().isEmpty()) {
                if (journey.unreachable()) {
                    RouteResult route = calculateRoute(journey, graph);
                    if (route.found()) {
                        AmbulanceJourney updated = journey.withRoute(
                                route, JourneyStatus.IN_PROGRESS, now);
                        journeyRepository.update(updated);
                        recordEvent(journey, route,
                                "Startup recovery — route restored",
                                "",
                                now,
                                "Destination reachable again after restart");
                    }
                }
                continue;
            }
            String unavailableRoad = firstUnavailableRoad(journey, graph);
            if (unavailableRoad != null) {
                reroute(journey, unavailableRoad,
                        "Stored route invalid at startup — road " + unavailableRoad + " unavailable",
                        now);
            }
        }
    }

    private String firstUnavailableRoad(AmbulanceJourney journey, CityRoadGraph graph) {
        List<String> route = journey.currentRoute();
        for (int index = 0; index < journey.currentRoadIds().size(); index++) {
            String roadId = journey.currentRoadIds().get(index);
            CityRoadGraph.RoadEdge edge = graph.searchEdge(roadId).orElse(null);
            if (edge == null || !edge.isActive()
                    || !edge.connects(route.get(index), route.get(index + 1))) {
                return roadId;
            }
        }
        return null;
    }

    private RerouteOutcome reroute(
            AmbulanceJourney journey, String responsibleRoadId, String reason, Instant now) {
        AmbulanceJourney invalidated = journey.withStatus(JourneyStatus.REROUTING, now);
        RouteResult route = calculateRoute(invalidated, roads.graph());
        boolean found = route.found();
        JourneyStatus restoredStatus = journey.status() == JourneyStatus.PLANNED
                ? JourneyStatus.PLANNED
                : JourneyStatus.IN_PROGRESS;
        AmbulanceJourney updated = found
                ? invalidated.withRoute(route, restoredStatus, now)
                : invalidated.withUnreachableRoute(now);
        journeyRepository.update(updated);
        String eventReason = found
                ? reason
                : reason + " — no alternative route; destination currently unreachable";
        ReroutingEvent event = recordEvent(
                journey,
                route,
                eventReason,
                responsibleRoadId,
                now,
                found ? "Alternative route calculated" : "Destination currently unreachable");
        return new RerouteOutcome(updated, event, route);
    }

    private RouteResult calculateRoute(AmbulanceJourney journey, CityRoadGraph graph) {
        return routes.findOnGraph(
                graph,
                journey.assignedAlgorithm(),
                journey.currentArea().name(),
                journey.destinationArea().name(),
                journey.objective());
    }

    private ReroutingEvent recordEvent(
            AmbulanceJourney previousJourney,
            RouteResult route,
            String reason,
            String responsibleRoadId,
            Instant now,
            String note) {
        boolean successful = route.found();
        List<String> newRoute = successful ? route.path() : List.of();
        List<String> newRoadIds = successful ? AmbulanceJourney.roadIdsOf(route) : List.of();
        String eventId = SequentialIds.next(
                "RR",
                historyRepository.findAll().stream().map(ReroutingEvent::eventId).toList(),
                6);
        ReroutingEvent event = new ReroutingEvent(
                eventId,
                previousJourney.journeyId(),
                previousJourney.currentRoute(),
                newRoute,
                previousJourney.currentRoadIds(),
                newRoadIds,
                reason,
                responsibleRoadId,
                previousJourney.assignedAlgorithm(),
                successful,
                now,
                note);
        return historyRepository.save(event);
    }

    private List<ReroutingEvent> sortedEvents(List<ReroutingEvent> events) {
        return events.stream()
                .sorted(Comparator.comparing(ReroutingEvent::timestamp).reversed()
                        .thenComparing(Comparator.comparing(ReroutingEvent::eventId).reversed()))
                .toList();
    }

    private AmbulanceJourney requireJourney(String journeyId) {
        return journeyRepository.findById(journeyId)
                .orElseThrow(() -> new EntityNotFoundException(
                        "Ambulance journey '" + journeyId + "' was not found."));
    }

    private static String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }
}
