package com.smartcity.domain.models;

import com.smartcity.algorithms.RouteAlgorithm;
import com.smartcity.algorithms.RouteObjective;
import com.smartcity.algorithms.RouteResult;
import com.smartcity.common.utilities.DomainValidation;
import com.smartcity.domain.enums.CityArea;
import com.smartcity.domain.enums.JourneyStatus;

import java.time.Instant;
import java.util.List;
import java.util.Objects;

/**
 * Active or historical ambulance journey between an emergency scene and a
 * destination hospital.
 *
 * <p>The route is stored as ordered area IDs and road IDs so the journey can be
 * restored from JSON after restart and checked against the live road graph.
 * An empty route with status {@link JourneyStatus#REROUTING} means the
 * destination is currently unreachable.</p>
 */
public record AmbulanceJourney(
        String journeyId,
        String emergencyCallId,
        CityArea startingArea,
        String destinationHospitalId,
        String destinationHospitalName,
        CityArea destinationArea,
        CityArea currentArea,
        List<String> currentRoute,
        List<String> currentRoadIds,
        RouteAlgorithm assignedAlgorithm,
        RouteObjective objective,
        JourneyStatus status,
        double totalDistanceKm,
        int totalTravelTimeMinutes,
        Instant estimatedArrivalTime,
        Instant createdAt,
        Instant updatedAt) {

    public AmbulanceJourney {
        journeyId = DomainValidation.requireIdentifier(journeyId, "journeyId");
        emergencyCallId = DomainValidation.requireIdentifier(emergencyCallId, "emergencyCallId");
        startingArea = Objects.requireNonNull(startingArea, "startingArea");
        destinationHospitalId = DomainValidation.requireIdentifier(
                destinationHospitalId, "destinationHospitalId");
        destinationHospitalName = DomainValidation.requireText(
                destinationHospitalName, "destinationHospitalName");
        destinationArea = Objects.requireNonNull(destinationArea, "destinationArea");
        currentArea = Objects.requireNonNull(currentArea, "currentArea");
        currentRoute = List.copyOf(Objects.requireNonNull(currentRoute, "currentRoute"));
        currentRoadIds = List.copyOf(Objects.requireNonNull(currentRoadIds, "currentRoadIds"));
        assignedAlgorithm = Objects.requireNonNull(assignedAlgorithm, "assignedAlgorithm");
        objective = Objects.requireNonNull(objective, "objective");
        status = Objects.requireNonNull(status, "status");
        totalDistanceKm = DomainValidation.requireNonNegativeFinite(
                totalDistanceKm, "totalDistanceKm");
        totalTravelTimeMinutes = DomainValidation.requireNonNegative(
                totalTravelTimeMinutes, "totalTravelTimeMinutes");
        estimatedArrivalTime = DomainValidation.requireTimestamp(
                estimatedArrivalTime, "estimatedArrivalTime");
        createdAt = DomainValidation.requireTimestamp(createdAt, "createdAt");
        updatedAt = DomainValidation.requireTimestamp(updatedAt, "updatedAt");

        validateRoute(currentRoute);
        for (String roadId : currentRoadIds) {
            DomainValidation.requireIdentifier(roadId, "currentRoadIds");
        }
        if (currentRoute.isEmpty()) {
            if (!currentRoadIds.isEmpty()) {
                throw new IllegalArgumentException(
                        "An empty currentRoute must not contain road IDs");
            }
        } else {
            if (currentRoute.size() != currentRoadIds.size() + 1) {
                throw new IllegalArgumentException(
                        "currentRoute must contain exactly one more area than road IDs");
            }
            if (!currentRoute.get(0).equals(currentArea.name())) {
                throw new IllegalArgumentException(
                        "currentRoute must start at currentArea " + currentArea);
            }
            if (!currentRoute.get(currentRoute.size() - 1).equals(destinationArea.name())) {
                throw new IllegalArgumentException(
                        "currentRoute must end at destinationArea " + destinationArea);
            }
        }
    }

    public static List<String> roadIdsOf(RouteResult result) {
        return result.roads().stream()
                .map(com.smartcity.algorithms.CityRoadGraph.RoadEdge::roadId)
                .toList();
    }

    public boolean isActive() {
        return status.isActive();
    }

    public boolean hasRoute() {
        return !currentRoute.isEmpty();
    }

    public boolean unreachable() {
        return status == JourneyStatus.REROUTING && currentRoute.isEmpty();
    }

    /** Returns a copy with a new lifecycle status and update timestamp. */
    public AmbulanceJourney withStatus(JourneyStatus newStatus, Instant timestamp) {
        return new AmbulanceJourney(
                journeyId, emergencyCallId, startingArea,
                destinationHospitalId, destinationHospitalName, destinationArea,
                currentArea, currentRoute, currentRoadIds,
                assignedAlgorithm, objective, newStatus,
                totalDistanceKm, totalTravelTimeMinutes, estimatedArrivalTime,
                createdAt, timestamp);
    }

    /**
     * Returns a copy updated with a newly calculated route. An unreachable
     * result marks the route invalid and moves the journey to REROUTING.
     */
    public AmbulanceJourney withRoute(RouteResult result, JourneyStatus newStatus, Instant timestamp) {
        Objects.requireNonNull(result, "result");
        if (!result.found()) {
            return withUnreachableRoute(timestamp);
        }
        Instant arrival = timestamp.plusSeconds(result.totalTravelTimeMinutes() * 60L);
        return new AmbulanceJourney(
                journeyId, emergencyCallId, startingArea,
                destinationHospitalId, destinationHospitalName, destinationArea,
                currentArea, result.path(), roadIdsOf(result),
                assignedAlgorithm, objective, newStatus,
                result.totalDistanceKm(), result.totalTravelTimeMinutes(), arrival,
                createdAt, timestamp);
    }

    /**
     * Returns a copy with the route marked invalid because no alternative route
     * currently exists. The journey stays active in {@link JourneyStatus#REROUTING}.
     */
    public AmbulanceJourney withUnreachableRoute(Instant timestamp) {
        return new AmbulanceJourney(
                journeyId, emergencyCallId, startingArea,
                destinationHospitalId, destinationHospitalName, destinationArea,
                currentArea, List.of(), List.of(),
                assignedAlgorithm, objective, JourneyStatus.REROUTING,
                0, 0, timestamp, createdAt, timestamp);
    }

    private static void validateRoute(List<String> route) {
        for (String areaId : route) {
            DomainValidation.requireText(areaId, "currentRoute");
            try {
                CityArea.valueOf(areaId);
            } catch (IllegalArgumentException exception) {
                throw new IllegalArgumentException(
                        "currentRoute contains an unknown city area: " + areaId, exception);
            }
        }
    }
}
