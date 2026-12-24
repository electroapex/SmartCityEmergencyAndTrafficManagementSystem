package com.smartcity.cli.commands.interactive;

import com.smartcity.algorithms.CityRoadGraph;
import com.smartcity.algorithms.RouteAlgorithm;
import com.smartcity.algorithms.RouteObjective;
import com.smartcity.algorithms.RouteResult;
import com.smartcity.cli.formatters.TuiTheme;
import com.smartcity.domain.enums.CityArea;
import com.smartcity.domain.enums.JourneyStatus;
import com.smartcity.domain.models.AmbulanceJourney;
import com.smartcity.domain.models.EmergencyCall;
import com.smartcity.domain.models.Hospital;
import com.smartcity.domain.models.ReroutingEvent;
import com.smartcity.domain.models.Road;
import com.smartcity.persistence.json.AreaCatalogEntry;
import com.smartcity.services.AmbulanceJourneyService;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * Active Ambulance Journeys, journey detail, rerouting history and simulation
 * screens for Phase 09.
 */
public final class JourneyScreens {

    private JourneyScreens() {
    }

    public static List<String> dashboardLines(TuiContext context, TuiTheme style) {
        List<String> lines = new ArrayList<>();
        List<AmbulanceJourney> active = context.journeys().activeJourneys();
        long rerouting = active.stream().filter(AmbulanceJourney::unreachable).count();
        long events = context.journeys().reroutingHistory().size();
        lines.add(style.accent("  ◆  ACTIVE AMBULANCE JOURNEYS"));
        lines.add("  Active: " + active.size()
                + "  │  Awaiting reroute (unreachable): " + rerouting
                + "  │  Rerouting events: " + events);
        lines.add(style.dim("  Routes use the live road graph; closed roads are excluded automatically."));
        lines.add("");
        return lines;
    }

    // ------------------------------------------------------------------
    // Plan journey
    // ------------------------------------------------------------------

    public static TuiScreen planForm(TuiContext context, TuiTheme style) {
        List<EmergencyCall> calls = context.dispatches().findAll().stream()
                .filter(call -> !call.status().isTerminal())
                .toList();
        List<AreaCatalogEntry> areas = context.roads().areas();
        List<Hospital> hospitals = context.hospitals().findAllHospitals();

        List<FormField> fields = List.of(
                new ChoiceField<>("emergency", "Emergency Call", true, calls,
                        call -> call.callId() + "  " + call.priority().name()
                                + "  " + call.location() + "  [" + call.status().name() + "]"),
                new ChoiceField<>("from", "Starting Area", true, areas,
                        area -> area.displayName() + " [" + area.id() + "]"),
                new ChoiceField<>("hospital", "Destination Hospital", true, hospitals,
                        hospital -> hospital.name() + " [" + hospital.hospitalId() + "] · "
                                + hospital.area().displayName()),
                new ChoiceField<>("algorithm", "Assigned Algorithm", true,
                        List.of(RouteAlgorithm.values()), RouteAlgorithm::label),
                new ChoiceField<>("objective", "Optimization Objective", true,
                        List.of(RouteObjective.values()), RouteObjective::label));

        return new FormScreen("Plan Ambulance Journey", fields, form -> {
            EmergencyCall call = form.choice("emergency");
            AreaCatalogEntry from = form.choice("from");
            Hospital hospital = form.choice("hospital");
            RouteAlgorithm algorithm = form.choice("algorithm");
            RouteObjective objective = form.choice("objective");
            AmbulanceJourney journey = context.journeys().planJourney(
                    call.callId(),
                    CityArea.valueOf(from.id()),
                    hospital.hospitalId(),
                    algorithm,
                    objective);
            return ScreenResult.replace(ScreenSupport.success(
                    style,
                    "Ambulance Journey Planned",
                    "Journey " + journey.journeyId() + " was planned for emergency "
                            + journey.emergencyCallId() + ".",
                    List.of(
                            routeWithRoads(context.roads().graph(),
                                    journey.currentRoute(), journey.currentRoadIds()),
                            String.format(Locale.ROOT,
                                    "Distance: %.2f km  │  Travel time: %d min",
                                    journey.totalDistanceKm(), journey.totalTravelTimeMinutes()),
                            "Algorithm: " + journey.assignedAlgorithm().label()
                                    + " · " + journey.objective().label(),
                            "Destination: " + journey.destinationHospitalName()
                                    + " (" + journey.destinationArea().displayName() + ")",
                            "Estimated arrival: " + TuiFormats.timestamp(journey.estimatedArrivalTime()),
                            "Emergency call status is now DISPATCHED.")));
        }, ScreenResult::pop, style);
    }

    // ------------------------------------------------------------------
    // Active journeys table and detail
    // ------------------------------------------------------------------

    public static TuiScreen journeysScreen(TuiContext context, TuiTheme style) {
        return new TableScreen<>(
                "Active Ambulance Journeys",
                context.journeys()::activeJourneys,
                List.of(
                        TableColumn.of("Journey ID", AmbulanceJourney::journeyId),
                        TableColumn.of("Emergency", AmbulanceJourney::emergencyCallId),
                        TableColumn.of("Area", journey ->
                                context.roads().graph().displayName(journey.currentArea().name())),
                        TableColumn.of("Destination", AmbulanceJourney::destinationHospitalName),
                        TableColumn.of("Algorithm",
                                journey -> journey.assignedAlgorithm().label()),
                        TableColumn.of("Route", journey -> routeLabel(
                                context.roads().graph(), journey.currentRoute())),
                        TableColumn.of("Status", journey -> journey.status().name()),
                        TableColumn.of("ETA", journey -> {
                            String stamp = TuiFormats.timestamp(journey.estimatedArrivalTime());
                            return stamp.substring(Math.max(0, stamp.length() - 5));
                        })),
                journey -> ScreenResult.push(journeyDetail(context, journey.journeyId(), style)),
                ScreenResult::pop,
                style);
    }

    public static TuiScreen journeyDetail(TuiContext context, String journeyId, TuiTheme style) {
        AmbulanceJourney journey = context.journeys().findById(journeyId).orElse(null);
        List<MenuItem> items = new ArrayList<>();
        if (journey != null) {
            if (journey.status() == JourneyStatus.PLANNED) {
                items.add(MenuItem.of("Start Journey",
                        "Mark this planned ambulance journey as IN_PROGRESS",
                        () -> {
                            context.journeys().startJourney(journeyId);
                            return ScreenResult.replace(journeyDetail(context, journeyId, style));
                        }));
            }
            if (journey.isActive() && journey.hasRoute()) {
                items.add(MenuItem.of("Simulate Road Closure on This Journey",
                        "Hypothetical closure on this route without changing persisted data",
                        () -> ScreenResult.push(simulateRoadForm(context, journeyId, style))));
            }
            if (journey.isActive()) {
                items.add(MenuItem.of("Complete Journey",
                        "Mark the ambulance journey as COMPLETED",
                        () -> {
                            AmbulanceJourney completed = context.journeys().completeJourney(journeyId);
                            return ScreenResult.replace(ScreenSupport.success(
                                    style,
                                    "Journey Completed",
                                    "Journey " + completed.journeyId() + " is now COMPLETED.",
                                    List.of("Destination: " + completed.destinationHospitalName()
                                            + " (" + completed.destinationArea().displayName() + ")")));
                        }));
                items.add(MenuItem.of("Cancel Journey",
                        "Cancel this ambulance journey after confirmation",
                        () -> ScreenResult.push(cancelConfirmation(context, journey, style))));
            }
        }
        items.add(MenuItem.of("View Rerouting History for This Journey",
                "Show all automatic and recovery rerouting events for this journey",
                () -> ScreenResult.push(historyTable(
                        context,
                        new AmbulanceJourneyService.ReroutingFilter(
                                journeyId, null, null, null),
                        style))));
        items.add(MenuItem.of("Back to Active Journeys",
                "Return to the active ambulance journey list",
                ScreenResult::pop));

        return new MenuScreen(
                "Journey " + journeyId,
                () -> journeyDetailHeader(context, journeyId, style),
                items,
                (item, index) -> switch (item.label()) {
                    case "Start Journey" -> style.green("GO  ");
                    case "Complete Journey" -> style.successBadge("DONE");
                    case "Cancel Journey" -> style.errorBadge("STOP");
                    case "Simulate Road Closure on This Journey" -> style.amber("SIM ");
                    case "View Rerouting History for This Journey" -> style.violet("HIST");
                    default -> style.dim("BACK");
                },
                ScreenResult::pop,
                style);
    }

    private static TuiScreen cancelConfirmation(
            TuiContext context, AmbulanceJourney journey, TuiTheme style) {
        return new ConfirmationScreen(
                "Cancel Journey",
                List.of(
                        "Cancel ambulance journey " + journey.journeyId()
                                + " for emergency " + journey.emergencyCallId() + "?",
                        "The journey will be marked CANCELLED and will no longer be rerouted."),
                "Cancel Journey",
                "Keep Journey",
                false,
                () -> {
                    context.journeys().cancelJourney(journey.journeyId());
                    return ScreenResult.replace(ScreenSupport.success(
                            style,
                            "Journey Cancelled",
                            "Journey " + journey.journeyId() + " is now CANCELLED.",
                            List.of("The emergency call record is unchanged.")));
                },
                ScreenResult::pop,
                style);
    }

    private static List<String> journeyDetailHeader(
            TuiContext context, String journeyId, TuiTheme style) {
        CityRoadGraph graph = context.roads().graph();
        List<String> lines = new ArrayList<>();
        lines.add(style.accent("  ◆  AMBULANCE JOURNEY — " + journeyId));
        AmbulanceJourney journey = context.journeys().findById(journeyId).orElse(null);
        if (journey == null) {
            lines.add(style.red("  This journey no longer exists."));
            lines.add("");
            return lines;
        }
        lines.add("  Emergency: " + journey.emergencyCallId()
                + "  │  Status: " + statusText(journey.status(), style)
                + "  │  Algorithm: " + journey.assignedAlgorithm().label()
                + " · " + journey.objective().label());
        lines.add("  Start: " + journey.startingArea().displayName()
                + "  │  Current location: " + graph.displayName(journey.currentArea().name())
                + "  │  Destination: " + journey.destinationHospitalName()
                + " (" + journey.destinationArea().displayName() + ")");
        if (journey.hasRoute()) {
            lines.add("  Current route:");
            lines.add("    " + routeWithRoads(graph, journey.currentRoute(), journey.currentRoadIds()));
            lines.add("    Distance: " + String.format(Locale.ROOT, "%.2f km", journey.totalDistanceKm())
                    + "  │  Estimated travel time: " + journey.totalTravelTimeMinutes() + " min"
                    + "  │  ETA: " + TuiFormats.timestamp(journey.estimatedArrivalTime()));
        } else {
            lines.add(style.errorBadge(" UNREACHABLE ")
                    + "  Destination currently unreachable; no active alternative route exists.");
        }
        lines.add(style.dim("  Updated: " + TuiFormats.timestamp(journey.updatedAt())));
        List<ReroutingEvent> history = context.journeys().historyForJourney(journeyId);
        lines.add(style.secondary("  Rerouting history (" + history.size() + " events):"));
        if (history.isEmpty()) {
            lines.add(style.dim("    No rerouting events yet."));
        } else {
            for (ReroutingEvent event : history.stream().limit(3).toList()) {
                lines.add(style.dim("    " + event.eventId() + "  "
                        + TuiFormats.timestamp(event.timestamp()) + "  "
                        + roadLabel(graph, event.responsibleRoadId()) + "  "
                        + (event.successful() ? "ROUTE FOUND" : "UNREACHABLE")
                        + "  " + event.algorithm().label()));
                lines.add(style.dim("      " + routeLabel(graph, event.previousRoute())
                        + "  →  " + routeLabel(graph, event.newRoute())));
            }
        }
        lines.add("");
        return lines;
    }

    // ------------------------------------------------------------------
    // Rerouting history and filters
    // ------------------------------------------------------------------

    public static TuiScreen historyFilterForm(TuiContext context, TuiTheme style) {
        Set<String> journeys = new LinkedHashSet<>();
        Set<String> roads = new LinkedHashSet<>();
        for (ReroutingEvent event : context.journeys().reroutingHistory()) {
            journeys.add(event.journeyId());
            if (!event.responsibleRoadId().isEmpty()) {
                roads.add(event.responsibleRoadId());
            }
        }
        for (AmbulanceJourney journey : context.journeys().findAll()) {
            journeys.add(journey.journeyId());
        }

        List<String> journeyOptions = new ArrayList<>();
        journeyOptions.add("");
        journeyOptions.addAll(journeys);
        List<String> roadOptions = new ArrayList<>();
        roadOptions.add("");
        roadOptions.addAll(roads);
        List<String> algorithmOptions = List.of("ALL", "DIJKSTRA", "ASTAR");

        List<FormField> fields = List.of(
                new ChoiceField<>("journey", "Journey", true, journeyOptions,
                        value -> value.isEmpty() ? "All journeys" : value),
                new ChoiceField<>("outcome", "Outcome", true,
                        List.of("ALL", "FOUND", "UNREACHABLE"),
                        value -> switch (value) {
                            case "FOUND" -> "Route found (alternative)";
                            case "UNREACHABLE" -> "Destination unreachable";
                            default -> "All outcomes";
                        }),
                new ChoiceField<>("algorithm", "Algorithm", true, algorithmOptions,
                        value -> switch (value) {
                            case "DIJKSTRA" -> "Dijkstra";
                            case "ASTAR" -> "A*";
                            default -> "All algorithms";
                        }),
                new ChoiceField<>("road", "Responsible Road", true, roadOptions,
                        value -> value.isEmpty() ? "All roads" : value));

        return new FormScreen("Filter Rerouting History", fields, form -> {
            String journey = form.text("journey").isEmpty() ? null : form.text("journey");
            String outcome = form.text("outcome");
            Boolean successful = switch (outcome) {
                case "FOUND" -> Boolean.TRUE;
                case "UNREACHABLE" -> Boolean.FALSE;
                default -> null;
            };
            String algorithmValue = form.text("algorithm");
            RouteAlgorithm algorithm = switch (algorithmValue) {
                case "DIJKSTRA" -> RouteAlgorithm.DIJKSTRA;
                case "ASTAR" -> RouteAlgorithm.ASTAR;
                default -> null;
            };
            String road = form.text("road").isEmpty() ? null : form.text("road");
            AmbulanceJourneyService.ReroutingFilter filter = new AmbulanceJourneyService.ReroutingFilter(
                    journey, successful, algorithm, road);
            return ScreenResult.replace(historyTable(context, filter, style));
        }, ScreenResult::pop, style);
    }

    public static TuiScreen historyTable(
            TuiContext context,
            AmbulanceJourneyService.ReroutingFilter filter,
            TuiTheme style) {
        CityRoadGraph graph = context.roads().graph();
        return new TableScreen<>(
                "Rerouting History",
                () -> context.journeys().reroutingHistory(filter),
                List.of(
                        TableColumn.of("Time", event -> {
                            String stamp = TuiFormats.timestamp(event.timestamp());
                            return stamp.substring(Math.max(0, stamp.length() - 11));
                        }),
                        TableColumn.of("Journey", ReroutingEvent::journeyId),
                        TableColumn.of("Road", event -> roadLabel(graph, event.responsibleRoadId())),
                        TableColumn.of("Previous Route", event -> routeLabel(graph, event.previousRoute())),
                        TableColumn.of("New Route", event -> event.successful()
                                ? routeLabel(graph, event.newRoute())
                                : "UNREACHABLE"),
                        TableColumn.of("Reason", ReroutingEvent::reason),
                        TableColumn.of("Algorithm", event -> event.algorithm().label()),
                        TableColumn.of("Outcome", event -> event.successful() ? "FOUND" : "UNREACHABLE")),
                event -> ScreenResult.push(eventDetail(context, event, style)),
                ScreenResult::pop,
                style);
    }

    private static TuiScreen eventDetail(TuiContext context, ReroutingEvent event, TuiTheme style) {
        CityRoadGraph graph = context.roads().graph();
        return new InfoScreen(
                "Rerouting Event " + event.eventId(),
                () -> List.of(
                        "Event ID:         " + event.eventId(),
                        "Journey:          " + event.journeyId(),
                        "Algorithm used:   " + event.algorithm().label(),
                        "Outcome:          " + (event.successful()
                                ? "ROUTE FOUND" : "UNREACHABLE — no alternative route"),
                        "Timestamp:        " + TuiFormats.timestamp(event.timestamp()),
                        "Responsible road: " + roadLabel(graph, event.responsibleRoadId()),
                        "Reason:           " + event.reason(),
                        "",
                        "Previous route:",
                        "  " + routeWithRoads(graph, event.previousRoute(), event.previousRoadIds()),
                        "New route:",
                        "  " + (event.successful()
                                ? routeWithRoads(graph, event.newRoute(), event.newRoadIds())
                                : "(unreachable — destination currently has no active route)"),
                        "",
                        "Note: " + (event.note().isEmpty() ? "(none)" : event.note())),
                ScreenResult::pop,
                style);
    }

    // ------------------------------------------------------------------
    // Simulation (no persistence)
    // ------------------------------------------------------------------

    public static TuiScreen simulateJourneyForm(TuiContext context, TuiTheme style) {
        List<AmbulanceJourney> candidates = context.journeys().activeJourneys().stream()
                .filter(AmbulanceJourney::hasRoute)
                .toList();
        List<FormField> fields = List.of(
                new ChoiceField<>("journey", "Active Journey", true, candidates,
                        journey -> journey.journeyId() + "  " + journey.emergencyCallId()
                                + "  " + context.roads().graph().displayName(journey.currentArea().name())
                                + " → " + journey.destinationArea().displayName()
                                + "  [" + journey.status().name() + "]"));

        return new FormScreen("Simulate Road Closure", fields, form -> {
            AmbulanceJourney journey = form.choice("journey");
            return ScreenResult.replace(simulateRoadForm(context, journey.journeyId(), style));
        }, ScreenResult::pop, style);
    }

    public static TuiScreen simulateRoadForm(
            TuiContext context, String journeyId, TuiTheme style) {
        AmbulanceJourney journey = context.journeys().findById(journeyId).orElse(null);
        List<Road> routeRoads = new ArrayList<>();
        if (journey != null) {
            for (String roadId : journey.currentRoadIds()) {
                context.roads().findById(roadId).ifPresent(routeRoads::add);
            }
        }
        List<FormField> fields = List.of(
                new ChoiceField<>("road", "Road on Route", true, routeRoads,
                        road -> road.roadId() + "  " + road.startArea().displayName()
                                + (road.oneWay() ? " → " : " ↔ ") + road.endArea().displayName()
                                + "  [" + road.status().name() + "]"),
                TextField.optional("reason", "Simulated Closure Reason", null));

        return new FormScreen("Simulate Closure on " + journeyId, fields, form -> {
            Road road = form.choice("road");
            AmbulanceJourneyService.SimulationResult result = context.journeys().simulateClosure(
                    journeyId, road.roadId(), form.text("reason"));
            return ScreenResult.replace(simulationResultScreen(context, result, style));
        }, ScreenResult::pop, style);
    }

    public static TuiScreen simulationResultScreen(
            TuiContext context, AmbulanceJourneyService.SimulationResult result, TuiTheme style) {
        return new MenuScreen(
                "Simulation Result",
                () -> simulationHeader(context, result, style),
                List.of(
                        MenuItem.of("Simulate Another Road on This Journey",
                                "Try a different closure on the same journey (still simulation only)",
                                () -> ScreenResult.replace(
                                        simulateRoadForm(context, result.journey().journeyId(), style))),
                        MenuItem.of("Back to Previous Screen",
                                "Return without changing any persisted road, journey or history",
                                ScreenResult::pop)),
                (item, index) -> index == 0 ? style.amber("SIM ") : style.dim("BACK"),
                ScreenResult::pop,
                style);
    }

    private static List<String> simulationHeader(
            TuiContext context,
            AmbulanceJourneyService.SimulationResult result,
            TuiTheme style) {
        CityRoadGraph graph = context.roads().graph();
        AmbulanceJourney journey = result.journey();
        RouteResult simulated = result.simulatedResult();
        List<String> lines = new ArrayList<>();
        lines.add(style.warningBadge(" SIMULATION ONLY ")
                + "  No roads, journeys or rerouting history were modified.");
        lines.add(style.accent("  ◆  CLOSURE SIMULATION — " + journey.journeyId()
                + " · emergency " + journey.emergencyCallId()));
        lines.add("  Simulated closed road: " + roadLabel(graph, result.responsibleRoadId())
                + (result.reason().isEmpty() ? "" : "  │  Reason: " + result.reason()));
        lines.add("  Algorithm: " + journey.assignedAlgorithm().label()
                + " · " + journey.objective().label()
                + "  │  Current location: " + graph.displayName(journey.currentArea().name())
                + "  →  " + journey.destinationArea().displayName());
        lines.add("");
        lines.add(style.secondary("  OLD ROUTE (current persisted journey):"));
        lines.add("    " + routeWithRoads(graph, result.previousRoute(), result.previousRoadIds()));
        lines.add("    Distance: " + String.format(Locale.ROOT, "%.2f km", result.previousDistanceKm())
                + "  │  Travel time: " + result.previousTravelTimeMinutes() + " min");
        lines.add("");
        lines.add(style.secondary("  NEW ROUTE (simulated alternative):"));
        if (simulated.found()) {
            lines.add("    " + routeWithRoads(graph, simulated.path(),
                    AmbulanceJourney.roadIdsOf(simulated)));
            lines.add("    Distance: " + String.format(Locale.ROOT, "%.2f km", simulated.totalDistanceKm())
                    + "  │  Travel time: " + simulated.totalTravelTimeMinutes() + " min");
            double deltaKm = simulated.totalDistanceKm() - result.previousDistanceKm();
            int deltaMin = simulated.totalTravelTimeMinutes() - result.previousTravelTimeMinutes();
            lines.add(style.dim(String.format(Locale.ROOT,
                    "    Change: %+.2f km  │  %+d min  │  Visited: %d  │  Explored edges: %d  │  %.3f ms",
                    deltaKm, deltaMin, simulated.visitedNodes(),
                    simulated.exploredEdges(), simulated.executionMillis())));
        } else {
            lines.add("    " + style.errorBadge(" UNREACHABLE ")
                    + "  No alternative route exists in this simulated network state.");
            lines.add(style.dim("    Visited: " + simulated.visitedNodes()
                    + "  │  Explored edges: " + simulated.exploredEdges()
                    + "  │  " + String.format(Locale.ROOT, "%.3f ms", simulated.executionMillis())));
        }
        lines.add("");
        lines.add(style.dim("  Persisted road status, journey routes and rerouting history are unchanged."));
        lines.add("");
        return lines;
    }

    // ------------------------------------------------------------------
    // Formatting helpers (shared with ClosureScreens)
    // ------------------------------------------------------------------

    static String routeLabel(CityRoadGraph graph, List<String> route) {
        if (route.isEmpty()) {
            return "(none)";
        }
        return route.stream()
                .map(graph::displayName)
                .collect(java.util.stream.Collectors.joining(" → "));
    }

    static String routeWithRoads(
            CityRoadGraph graph, List<String> route, List<String> roadIds) {
        if (route.isEmpty()) {
            return "(no active route — destination currently unreachable)";
        }
        StringBuilder text = new StringBuilder(graph.displayName(route.get(0)));
        for (int index = 0; index < roadIds.size() && index + 1 < route.size(); index++) {
            text.append(" → [").append(roadIds.get(index)).append("] → ")
                    .append(graph.displayName(route.get(index + 1)));
        }
        return text.toString();
    }

    static String roadLabel(CityRoadGraph graph, String roadId) {
        if (roadId == null || roadId.isBlank()) {
            return "(none)";
        }
        return graph.searchEdge(roadId)
                .map(edge -> edge.roadId() + " " + graph.displayName(edge.fromId())
                        + (edge.oneWay() ? " → " : " ↔ ") + graph.displayName(edge.toId()))
                .orElse(roadId + " (not in current network)");
    }

    private static String statusText(JourneyStatus status, TuiTheme style) {
        return switch (status) {
            case PLANNED -> style.accent(status.name());
            case IN_PROGRESS -> style.green(status.name());
            case REROUTING -> style.errorBadge(" " + status.name() + " ");
            case COMPLETED -> style.successBadge(" " + status.name() + " ");
            case CANCELLED -> style.dim(status.name());
        };
    }
}
