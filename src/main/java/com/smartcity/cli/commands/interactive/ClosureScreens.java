package com.smartcity.cli.commands.interactive;

import com.smartcity.algorithms.CityRoadGraph;
import com.smartcity.cli.formatters.TuiTheme;
import com.smartcity.domain.enums.RoadStatus;
import com.smartcity.domain.models.AmbulanceJourney;
import com.smartcity.domain.models.ReroutingEvent;
import com.smartcity.domain.models.Road;
import com.smartcity.domain.models.RoadHistoryEntry;
import com.smartcity.services.AmbulanceJourneyService;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

/**
 * Dedicated Road Closure Management screen and closure/reopen workflows with
 * automatic ambulance rerouting.
 */
public final class ClosureScreens {

    private ClosureScreens() {
    }

    public static TuiScreen menu(TuiContext context, TuiTheme style) {
        return new MenuScreen(
                "Road Closure Management",
                () -> header(context, style),
                List.of(
                        MenuItem.of("Close Road",
                                "Close a road; active journeys on it are rerouted automatically",
                                () -> ScreenResult.push(closeForm(context, style))),
                        MenuItem.of("Reopen Road",
                                "Reopen a closed road and restore unreachable journeys when possible",
                                () -> ScreenResult.push(reopenForm(context, style))),
                        MenuItem.of("View Closed Roads",
                                "Browse closed roads with status, distance and affected journeys",
                                () -> ScreenResult.push(closedRoadsTable(context, style))),
                        MenuItem.of("View Affected Journeys",
                                "Inspect active journeys currently touched by closed roads",
                                () -> ScreenResult.push(affectedJourneysTable(context, style))),
                        MenuItem.of("Return to Road Management",
                                "Back to the Road Network dashboard",
                                ScreenResult::pop)),
                (item, index) -> switch (index) {
                    case 0 -> style.errorBadge("[CLS]");
                    case 1 -> style.successBadge("[OPN]");
                    case 2 -> style.amber("[LIST]");
                    case 3 -> style.warningBadge("[JRN]");
                    default -> style.dim("[ ← ]");
                },
                ScreenResult::pop,
                style);
    }

    static List<String> header(TuiContext context, TuiTheme style) {
        CityRoadGraph graph = context.roads().graph();
        List<Road> all = context.roads().findAll();
        long closed = all.stream().filter(road -> road.status() == RoadStatus.CLOSED).count();
        int affected = context.journeys().currentlyAffectedJourneys().size();

        List<String> lines = new ArrayList<>();
        lines.add(style.accent("  ◆  ROAD CLOSURE MANAGEMENT"));
        lines.add("  Roads: " + all.size()
                + "  │  Closed: " + closed
                + "  │  Active journeys: " + context.journeys().activeJourneys().size()
                + "  │  Affected journeys: " + affected);
        lines.add("");
        if (all.isEmpty()) {
            lines.add(style.dim("  No roads registered yet."));
        } else {
            List<TableColumn<Road>> columns = roadColumns(context);
            List<Road> shown = all.stream()
                    .sorted(Comparator.comparing((Road road) -> road.status() != RoadStatus.CLOSED)
                            .thenComparing(Road::roadId))
                    .limit(4)
                    .toList();
            lines.addAll(TableScreen.renderTable(columns, shown, 114, style));
            if (all.size() > shown.size()) {
                lines.add(style.dim("  … " + (all.size() - shown.size())
                        + " more road(s); use View Closed Roads or View Road Network."));
            }
        }
        lines.add("");
        return lines;
    }

    private static List<TableColumn<Road>> roadColumns(TuiContext context) {
        return List.of(
                TableColumn.of("Road ID", Road::roadId),
                TableColumn.of("Starting Area", road -> road.startArea().displayName()),
                TableColumn.of("Destination Area", road -> road.endArea().displayName()),
                TableColumn.of("Current Status", road -> road.status().name()),
                TableColumn.of("Distance", road -> String.format(Locale.ROOT, "%.2f km", road.distanceKm())),
                TableColumn.of("Active Journeys Affected",
                        road -> Integer.toString(
                                context.journeys().affectedByRoad(road.roadId()).size())));
    }

    // ------------------------------------------------------------------
    // Close / reopen with rerouting
    // ------------------------------------------------------------------

    static TuiScreen closeForm(TuiContext context, TuiTheme style) {
        List<Road> candidates = context.roads().findAll().stream()
                .filter(road -> road.status() != RoadStatus.CLOSED)
                .toList();
        List<FormField> fields = List.of(
                new ChoiceField<>("road", "Road to Close", true, candidates,
                        ClosureScreens::roadLabel),
                TextField.optional("reason", "Closure Reason", null));

        return new FormScreen("Close Road", fields, form -> {
            Road road = form.choice("road");
            return closeWithConfirmation(context, road, form.text("reason"), style);
        }, ScreenResult::pop, style);
    }

    /**
     * Closes a road, requiring confirmation when active journeys use it.
     */
    static ScreenResult closeWithConfirmation(
            TuiContext context, Road road, String reason, TuiTheme style) {
        List<AmbulanceJourney> affected = context.journeys().affectedByRoad(road.roadId());
        if (affected.isEmpty()) {
            return closeAndNotify(context, road.roadId(), reason, style);
        }
        List<String> message = new ArrayList<>();
        message.add("Closing road " + road.roadId() + " ("
                + road.startArea().displayName() + " ↔ " + road.endArea().displayName()
                + ") affects " + affected.size() + " active ambulance journey(s):");
        for (AmbulanceJourney journey : affected) {
            message.add("  • " + journey.journeyId() + " (emergency "
                    + journey.emergencyCallId() + ") — route uses " + road.roadId());
        }
        message.add("Affected journeys will be rerouted automatically using their assigned algorithm.");
        return ScreenResult.replace(new ConfirmationScreen(
                "Confirm Road Closure",
                message,
                "Close & Reroute",
                "Cancel",
                false,
                () -> closeAndNotify(context, road.roadId(), reason, style),
                ScreenResult::pop,
                style));
    }

    static ScreenResult closeAndNotify(
            TuiContext context, String roadId, String reason, TuiTheme style) {
        AmbulanceJourneyService.ClosureOutcome outcome =
                context.journeys().closeRoad(roadId, reason);
        if (outcome.alreadyClosed()) {
            return ScreenResult.replace(ScreenSupport.warning(
                    style,
                    "Road Already Closed",
                    "Road " + roadId + " is already CLOSED; no changes were made.",
                    List.of()));
        }
        List<String> details = rerouteDetails(context, outcome);
        if (outcome.unreachableJourneys() > 0) {
            return ScreenResult.replace(ScreenSupport.warning(
                    style,
                    "Road Closed — Some Journeys Unreachable",
                    "Road " + roadId + " is now CLOSED and persisted in road history.",
                    details));
        }
        return ScreenResult.replace(ScreenSupport.success(
                style,
                outcome.affectedJourneys() == 0 ? "Road Closed" : "Road Closed & Journeys Rerouted",
                "Road " + roadId + " is now CLOSED and excluded from active routing.",
                details));
    }

    private static List<String> rerouteDetails(
            TuiContext context, AmbulanceJourneyService.ClosureOutcome outcome) {
        List<String> details = new ArrayList<>();
        details.add(outcome.road().startArea().displayName()
                + (outcome.road().oneWay() ? " → " : " ↔ ")
                + outcome.road().endArea().displayName()
                + "  │  " + String.format(Locale.ROOT, "%.2f km", outcome.road().distanceKm()));
        details.add("Affected active journeys: " + outcome.affectedJourneys()
                + "  │  Rerouted: " + outcome.reroutedJourneys()
                + "  │  Unreachable: " + outcome.unreachableJourneys());
        for (AmbulanceJourneyService.RerouteOutcome reroute : outcome.reroutes()) {
            AmbulanceJourney journey = reroute.journey();
            if (reroute.alternativeFound()) {
                details.add(journey.journeyId() + " [" + journey.assignedAlgorithm().label()
                        + "] rerouted: "
                        + JourneyScreens.routeLabel(context.roads().graph(),
                                reroute.event().previousRoute())
                        + " → " + JourneyScreens.routeLabel(context.roads().graph(),
                                reroute.event().newRoute())
                        + String.format(Locale.ROOT, " (%.2f km, %d min, ETA %s)",
                                journey.totalDistanceKm(), journey.totalTravelTimeMinutes(),
                                TuiFormats.timestamp(journey.estimatedArrivalTime())));
            } else {
                details.add(journey.journeyId() + " [" + journey.assignedAlgorithm().label()
                        + "] UNREACHABLE: destination currently unreachable; "
                        + "no alternative route exists.");
            }
        }
        details.add("Road record kept, status persisted and rerouting history recorded.");
        return details;
    }

    static TuiScreen reopenForm(TuiContext context, TuiTheme style) {
        List<Road> candidates = context.roads().findAll().stream()
                .filter(road -> road.status() == RoadStatus.CLOSED)
                .toList();
        List<FormField> fields = List.of(
                new ChoiceField<>("road", "Closed Road to Reopen", true, candidates,
                        ClosureScreens::roadLabel),
                TextField.optional("note", "Reopening Note", null));

        return new FormScreen("Reopen Road", fields, form -> {
            Road road = form.choice("road");
            return reopenAndNotify(context, road.roadId(), form.text("note"), style);
        }, ScreenResult::pop, style);
    }

    static ScreenResult reopenAndNotify(
            TuiContext context, String roadId, String note, TuiTheme style) {
        AmbulanceJourneyService.ReopenOutcome outcome = context.journeys().reopenRoad(roadId, note);
        if (outcome.alreadyOpen()) {
            return ScreenResult.replace(ScreenSupport.warning(
                    style,
                    "Road Already Open",
                    "Road " + roadId + " is already OPEN; no changes were made.",
                    List.of()));
        }
        List<String> details = new ArrayList<>();
        details.add("Road " + roadId + " is now OPEN and restored to active routing.");
        details.add("Unreachable journeys restored: " + outcome.restored().size()
                + "  │  Still unreachable: " + outcome.stillUnreachable().size());
        for (AmbulanceJourneyService.RerouteOutcome restored : outcome.restored()) {
            AmbulanceJourney journey = restored.journey();
            details.add(journey.journeyId() + " route restored: "
                    + JourneyScreens.routeWithRoads(context.roads().graph(),
                            journey.currentRoute(), journey.currentRoadIds())
                    + String.format(Locale.ROOT, " (%.2f km, %d min)",
                            journey.totalDistanceKm(), journey.totalTravelTimeMinutes()));
        }
        for (AmbulanceJourney journey : outcome.stillUnreachable()) {
            details.add(journey.journeyId() + " is still UNREACHABLE because other roads remain closed.");
        }
        details.add("Reopening and recovery events were recorded in rerouting history.");
        if (!outcome.stillUnreachable().isEmpty()) {
            return ScreenResult.replace(ScreenSupport.warning(
                    style,
                    "Road Reopened — Some Journeys Still Unreachable",
                    "Road " + roadId + " is now OPEN.",
                    details));
        }
        return ScreenResult.replace(ScreenSupport.success(
                style,
                outcome.restored().isEmpty() ? "Road Reopened" : "Road Reopened & Journeys Restored",
                "Road " + roadId + " is now OPEN.",
                details));
    }

    // ------------------------------------------------------------------
    // Closed roads and affected journeys tables
    // ------------------------------------------------------------------

    static TuiScreen closedRoadsTable(TuiContext context, TuiTheme style) {
        return new TableScreen<>(
                "Closed Roads",
                () -> context.roads().findAll().stream()
                        .filter(road -> road.status() == RoadStatus.CLOSED)
                        .sorted(Comparator.comparing(Road::roadId))
                        .toList(),
                roadColumns(context),
                road -> ScreenResult.push(closedRoadDetail(context, road, style)),
                ScreenResult::pop,
                style);
    }

    private static TuiScreen closedRoadDetail(TuiContext context, Road road, TuiTheme style) {
        return new InfoScreen(
                "Closed Road " + road.roadId(),
                () -> {
                    CityRoadGraph graph = context.roads().graph();
                    List<String> lines = new ArrayList<>();
                    lines.add("Road ID:          " + road.roadId());
                    lines.add("Route:            " + road.startArea().displayName()
                            + (road.oneWay() ? " → " : " ↔ ") + road.endArea().displayName());
                    lines.add("Current status:   " + road.status().name());
                    lines.add("Distance:         "
                            + String.format(Locale.ROOT, "%.2f km", road.distanceKm()));
                    lines.add("Travel time:      " + road.travelTimeMinutes() + " min");
                    lines.add("Direction:        " + (road.oneWay() ? "one-way" : "two-way"));
                    lines.add("Active journeys affected now: "
                            + context.journeys().affectedByRoad(road.roadId()).size());
                    lines.add("Unreachable journeys total: "
                            + context.journeys().activeJourneys().stream()
                                    .filter(AmbulanceJourney::unreachable).count());
                    lines.add("");
                    lines.add("Closure and reopening history:");
                    List<RoadHistoryEntry> history = context.roads().historyFor(road.roadId());
                    if (history.isEmpty()) {
                        lines.add("  No history recorded for this road.");
                    }
                    for (RoadHistoryEntry entry : history) {
                        if (entry.event() == com.smartcity.domain.enums.RoadEvent.CLOSED
                                || entry.event() == com.smartcity.domain.enums.RoadEvent.REOPENED) {
                            lines.add("  " + entry.entryId() + "  " + entry.event().name()
                                    + "  " + TuiFormats.timestamp(entry.occurredAt())
                                    + (entry.note().isEmpty() ? "" : " — " + entry.note()));
                        }
                    }
                    lines.add("");
                    lines.add("Rerouting events for this road: "
                            + context.journeys().reroutingHistory(
                                    new AmbulanceJourneyService.ReroutingFilter(
                                            null, null, null, road.roadId())).size());
                    return lines;
                },
                ScreenResult::pop,
                style);
    }

    public static TuiScreen affectedJourneysTable(TuiContext context, TuiTheme style) {
        return new TableScreen<>(
                "Affected Journeys",
                context.journeys()::currentlyAffectedJourneys,
                List.of(
                        TableColumn.of("Journey ID", AmbulanceJourney::journeyId),
                        TableColumn.of("Emergency ID", AmbulanceJourney::emergencyCallId),
                        TableColumn.of("Current Location", journey ->
                                context.roads().graph().displayName(journey.currentArea().name())),
                        TableColumn.of("Destination", journey ->
                                journey.destinationArea().displayName()),
                        TableColumn.of("Current Route", journey ->
                                JourneyScreens.routeLabel(
                                        context.roads().graph(), journey.currentRoute())),
                        TableColumn.of("Journey Status", journey -> journey.status().name()),
                        TableColumn.of("Estimated Arrival", journey ->
                                TuiFormats.timestamp(journey.estimatedArrivalTime()))),
                journey -> ScreenResult.push(
                        JourneyScreens.journeyDetail(context, journey.journeyId(), style)),
                ScreenResult::pop,
                style);
    }

    static TuiScreen reroutingHistoryForRoad(
            TuiContext context, String roadId, TuiTheme style) {
        return JourneyScreens.historyTable(
                context,
                new AmbulanceJourneyService.ReroutingFilter(null, null, null, roadId),
                style);
    }

    static ReroutingEvent latestEvent(TuiContext context, String journeyId) {
        List<ReroutingEvent> history = context.journeys().historyForJourney(journeyId);
        return history.isEmpty() ? null : history.get(0);
    }

    private static String roadLabel(Road road) {
        return road.roadId() + "  " + road.startArea().displayName()
                + (road.oneWay() ? " → " : " ↔ ")
                + road.endArea().displayName() + "  [" + road.status() + "]";
    }
}
