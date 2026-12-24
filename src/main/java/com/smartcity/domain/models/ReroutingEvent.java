package com.smartcity.domain.models;

import com.smartcity.algorithms.RouteAlgorithm;
import com.smartcity.common.utilities.DomainValidation;
import com.smartcity.domain.enums.CityArea;

import java.time.Instant;
import java.util.List;
import java.util.Objects;

/**
 * Persisted record of one automatic rerouting decision for an ambulance
 * journey, including the old route, the new route and the road responsible.
 */
public record ReroutingEvent(
        String eventId,
        String journeyId,
        List<String> previousRoute,
        List<String> newRoute,
        List<String> previousRoadIds,
        List<String> newRoadIds,
        String reason,
        String responsibleRoadId,
        RouteAlgorithm algorithm,
        boolean successful,
        Instant timestamp,
        String note) {

    public ReroutingEvent {
        eventId = DomainValidation.requireIdentifier(eventId, "eventId");
        journeyId = DomainValidation.requireIdentifier(journeyId, "journeyId");
        previousRoute = List.copyOf(Objects.requireNonNull(previousRoute, "previousRoute"));
        newRoute = List.copyOf(Objects.requireNonNull(newRoute, "newRoute"));
        previousRoadIds = List.copyOf(Objects.requireNonNull(previousRoadIds, "previousRoadIds"));
        newRoadIds = List.copyOf(Objects.requireNonNull(newRoadIds, "newRoadIds"));
        reason = DomainValidation.requireText(reason, "reason");
        responsibleRoadId = responsibleRoadId == null ? "" : responsibleRoadId.trim();
        if (!responsibleRoadId.isEmpty()) {
            responsibleRoadId = DomainValidation.requireIdentifier(
                    responsibleRoadId, "responsibleRoadId");
        }
        algorithm = Objects.requireNonNull(algorithm, "algorithm");
        timestamp = DomainValidation.requireTimestamp(timestamp, "timestamp");
        note = note == null ? "" : note.trim();

        validateRoute(previousRoute, previousRoadIds, "previousRoute");
        validateRoute(newRoute, newRoadIds, "newRoute");
    }

    private static void validateRoute(List<String> route, List<String> roads, String field) {
        for (String area : route) {
            DomainValidation.requireText(area, field);
            try {
                CityArea.valueOf(area);
            } catch (IllegalArgumentException exception) {
                throw new IllegalArgumentException(
                        field + " contains an unknown city area: " + area, exception);
            }
        }
        for (String roadId : roads) {
            DomainValidation.requireIdentifier(roadId, field);
        }
        if ((route.isEmpty() && !roads.isEmpty())
                || (!route.isEmpty() && route.size() != roads.size() + 1)) {
            throw new IllegalArgumentException(
                    field + " and its road IDs must describe a complete route");
        }
    }
}
