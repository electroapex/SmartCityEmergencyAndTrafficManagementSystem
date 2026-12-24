package com.smartcity.cli.commands.interactive;

import com.smartcity.algorithms.CityRoadGraph;
import com.smartcity.cli.formatters.TuiTheme;
import com.smartcity.domain.enums.CityArea;
import com.smartcity.domain.enums.RoadEvent;
import com.smartcity.domain.enums.RoadStatus;
import com.smartcity.domain.models.Road;
import com.smartcity.domain.models.RoadHistoryEntry;
import com.smartcity.persistence.json.AreaCatalogEntry;
import com.smartcity.services.RoadService;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Phase 07 Road Network Management screens, built on the custom
 * {@link CityRoadGraph} adjacency list and the JSON road repositories.
 */
public final class RoadScreens {

    private static final List<String> ROAD_TYPES =
            List.of("Arterial", "Collector", "Local", "Expressway");

    private RoadScreens() {
    }

    public static TuiScreen menu(TuiContext context) {
        TuiTheme style = ScreenSupport.style(context);
        return new MenuScreen(
                "Road Network",
                () -> dashboardHeader(context, style),
                List.of(
                        MenuItem.of("View City Areas",
                                "Registered Lahore areas with unique IDs and road counts",
                                () -> ScreenResult.push(areasTable(context, style))),
                        MenuItem.of("View Road Network",
                                "Browse all stored road segments and inspect details",
                                () -> ScreenResult.push(roadsTable(context, style))),
                        MenuItem.of("Add Road",
                                "Connect two areas with distance, time, type and direction",
                                () -> ScreenResult.push(addForm(context, style))),
                        MenuItem.of("Road Closure Management",
                                "Close/reopen roads, reroute ambulances and inspect affected journeys",
                                () -> ScreenResult.push(ClosureScreens.menu(context, style))),
                        MenuItem.of("Close Road",
                                "Close a road to traffic and reroute affected ambulance journeys",
                                () -> ScreenResult.push(statusForm(context, null, RoadStatus.CLOSED, style))),
                        MenuItem.of("Reopen Road",
                                "Reopen a closed road and restore unreachable journeys",
                                () -> ScreenResult.push(statusForm(context, null, RoadStatus.OPEN, style))),
                        MenuItem.of("Update Road Information",
                                "Edit distance, travel time, status and traffic weight",
                                () -> ScreenResult.push(updateForm(context, null, style))),
                        MenuItem.of("Remove Road",
                                "Permanently delete a road from the network",
                                () -> ScreenResult.push(removeForm(context, null, style))),
                        MenuItem.of("Inspect Adjacency List",
                                "View actual stored adjacency lists for all areas",
                                () -> ScreenResult.push(RoadGraphScreens.adjacency(context, style))),
                        MenuItem.of("Graph Connectivity Analysis",
                                "Run BFS and DFS for directed and undirected views",
                                () -> ScreenResult.push(RoadGraphScreens.connectivityForm(context, style))),
                        MenuItem.of("Return to Dashboard",
                                "Back to the main command center",
                                ScreenResult::pop)),
                (item, index) -> badge(index, style),
                ScreenResult::pop,
                style);
    }

    static List<String> dashboardHeader(TuiContext context, TuiTheme style) {
        RoadService.NetworkSummary summary = context.roads().summary();
        CityRoadGraph.ValidationResult validation = context.roads().validateGraph();
        List<String> lines = new ArrayList<>();
        lines.add(style.accent("  ◆  ROAD NETWORK DASHBOARD"));
        lines.add("  Areas: " + summary.totalAreas()
                + "  │  Roads: " + summary.totalRoads()
                + "  │  Active: " + summary.activeRoads()
                + "  │  Closed: " + summary.closedRoads()
                + "  │  Network connections: " + summary.totalConnections());
        lines.add(style.dim("  Validation: " + (validation.valid()
                ? "PASS — adjacency lists consistent"
                : "FAIL — " + String.join("; ", validation.issues()))));
        if (summary.recentlyModified().isEmpty()) {
            lines.add(style.dim("  Recently modified roads: none yet"));
        } else {
            StringBuilder recent = new StringBuilder("  Recently modified: ");
            for (int index = 0; index < summary.recentlyModified().size(); index++) {
                RoadHistoryEntry entry = summary.recentlyModified().get(index);
                if (index > 0) {
                    recent.append("  │  ");
                }
                String stamp = TuiFormats.timestamp(entry.occurredAt());
                recent.append(entry.roadId()).append(' ').append(entry.event().name())
                        .append(' ').append(stamp.substring(Math.max(0, stamp.length() - 5)));
            }
            lines.add(style.dim(recent.toString()));
        }
        lines.add("");
        return lines;
    }

    private static String badge(int index, TuiTheme style) {
        return switch (index) {
            case 0 -> style.lime("[ARE]");
            case 1 -> style.green("[NET]");
            case 2 -> style.accent("[ADD]");
            case 3 -> style.amber("[CLO]");
            case 4 -> style.red("[CLS]");
            case 5 -> style.teal("[OPN]");
            case 6 -> style.amber("[UPD]");
            case 7 -> style.critical("[DEL]");
            case 8 -> style.violet("[ADJ]");
            case 9 -> style.lime("[BFS]");
            default -> style.dim("[ ← ]");
        };
    }

    // ------------------------------------------------------------------
    // City areas
    // ------------------------------------------------------------------

    static TuiScreen areasTable(TuiContext context, TuiTheme style) {
        return new TableScreen<>(
                "City Areas",
                context.roads()::areas,
                List.of(
                        TableColumn.of("ID", AreaCatalogEntry::id),
                        TableColumn.of("Area", AreaCatalogEntry::displayName),
                        TableColumn.of("Outgoing", area -> Integer.toString(
                                graph(context).getNeighbors(area.id(), false).size())),
                        TableColumn.of("Active", area -> Integer.toString(
                                graph(context).getNeighbors(area.id(), true).size())),
                        TableColumn.of("Closed", area -> Integer.toString(
                                (int) graph(context).getNeighbors(area.id(), false).stream()
                                        .filter(edge -> !edge.isActive()).count())),
                        TableColumn.of("One-way In", area -> Integer.toString(
                                (int) graph(context).edges().stream()
                                        .filter(edge -> edge.oneWay() && edge.toId().equals(area.id()))
                                        .count()))),
                area -> ScreenResult.push(areaDetail(context, area, style)),
                ScreenResult::pop,
                style);
    }

    private static CityRoadGraph graph(TuiContext context) {
        return context.roads().graph();
    }

    private static TuiScreen areaDetail(TuiContext context, AreaCatalogEntry area, TuiTheme style) {
        return new InfoScreen(
                "Area " + area.displayName(),
                () -> {
                    CityRoadGraph graph = graph(context);
                    List<String> lines = new ArrayList<>();
                    graph.searchVertex(area.id()).ifPresent(vertex -> {
                        lines.add("Area ID:       " + vertex.id());
                        lines.add("Display name:  " + vertex.displayName());
                    });
                    lines.add("Registered:    YES");
                    lines.add("");
                    List<CityRoadGraph.RoadEdge> outgoing = graph.getNeighbors(area.id(), false);
                    lines.add("Stored outgoing roads (" + outgoing.size() + "):");
                    if (outgoing.isEmpty()) {
                        lines.add("  (none)");
                    }
                    for (CityRoadGraph.RoadEdge edge : outgoing) {
                        lines.add("  " + edge.roadId() + " → " + graph.displayName(edge.toId())
                                + "  |  " + String.format(Locale.ROOT, "%.1f km", edge.distanceKm())
                                + "  |  " + edge.travelTimeMinutes() + " min"
                                + "  |  " + edge.status().name()
                                + "  |  " + (edge.oneWay() ? "one-way" : "two-way"));
                    }
                    lines.add("");
                    List<CityRoadGraph.RoadEdge> incoming = graph.edges().stream()
                            .filter(edge -> edge.oneWay() && edge.toId().equals(area.id()))
                            .toList();
                    lines.add("Incoming one-way roads (" + incoming.size() + "):");
                    if (incoming.isEmpty()) {
                        lines.add("  (none)");
                    }
                    for (CityRoadGraph.RoadEdge edge : incoming) {
                        lines.add("  " + edge.roadId() + " " + graph.displayName(edge.fromId())
                                + " → " + area.displayName() + "  |  " + edge.status().name());
                    }
                    return lines;
                },
                ScreenResult::pop,
                style);
    }

    // ------------------------------------------------------------------
    // Road network table and detail
    // ------------------------------------------------------------------

    static TuiScreen roadsTable(TuiContext context, TuiTheme style) {
        return new TableScreen<>(
                "Road Network",
                context.roads()::findAll,
                List.of(
                        TableColumn.of("ID", Road::roadId),
                        TableColumn.of("From", road -> road.startArea().displayName()),
                        TableColumn.of("To", road -> road.endArea().displayName()),
                        TableColumn.of("Distance", road -> String.format(Locale.ROOT, "%.2f km", road.distanceKm())),
                        TableColumn.of("Time", road -> road.travelTimeMinutes() + " min"),
                        TableColumn.of("Status", road -> road.status().name()),
                        TableColumn.of("Direction", road -> road.oneWay() ? "one-way" : "two-way"),
                        TableColumn.of("Traffic", road -> road.hasTrafficWeight()
                                ? String.format(Locale.ROOT, "%.2f", road.trafficWeight())
                                : "-")),
                road -> ScreenResult.push(roadDetail(context, road.roadId(), style)),
                ScreenResult::pop,
                style);
    }

    static TuiScreen roadDetail(TuiContext context, String roadId, TuiTheme style) {
        return new MenuScreen(
                "Road " + roadId,
                () -> roadDetailHeader(context, roadId, style),
                List.of(
                        MenuItem.of("Change Road Status",
                                "Close this road or reopen it and record history",
                                () -> ScreenResult.push(statusForm(context, roadId, null, style))),
                        MenuItem.of("Update Road Information",
                                "Edit distance, travel time, status and traffic weight",
                                () -> ScreenResult.push(updateForm(context, roadId, style))),
                        MenuItem.of("View Closure History",
                                "Inspect all closure and reopening events for this road",
                                () -> ScreenResult.push(historyInfo(context, roadId, style))),
                        MenuItem.of("Remove Road",
                                "Delete this road permanently from the network",
                                () -> ScreenResult.push(removeForm(context, roadId, style))),
                        MenuItem.of("Back to Road Network",
                                "Return to the road list",
                                ScreenResult::pop)),
                (item, index) -> switch (index) {
                    case 0 -> style.amber("[STS]");
                    case 1 -> style.accent("[UPD]");
                    case 2 -> style.violet("[HIS]");
                    case 3 -> style.critical("[DEL]");
                    default -> style.dim("[ ← ]");
                },
                ScreenResult::pop,
                style);
    }

    private static List<String> roadDetailHeader(TuiContext context, String roadId, TuiTheme style) {
        List<String> lines = new ArrayList<>();
        lines.add(style.accent("  ◆  ROAD DETAILS — " + roadId));
        Road road = context.roads().findById(roadId).orElse(null);
        if (road == null) {
            lines.add(style.red("  This road is no longer in the network."));
            lines.add("");
            return lines;
        }
        lines.add("  " + road.startArea().displayName() + (road.oneWay() ? " → " : " ↔ ")
                + road.endArea().displayName()
                + "  |  " + String.format(Locale.ROOT, "%.2f km", road.distanceKm())
                + "  |  " + road.travelTimeMinutes() + " min"
                + "  |  " + road.status().name()
                + "  |  " + (road.oneWay() ? "one-way" : "two-way")
                + "  |  traffic " + (road.hasTrafficWeight()
                        ? String.format(Locale.ROOT, "%.2f", road.trafficWeight()) : "n/a"));
        List<RoadHistoryEntry> entries = context.roads().historyFor(roadId);
        entries.stream().filter(entry -> entry.event() == RoadEvent.CREATED).findFirst()
                .ifPresent(created -> lines.add(style.dim("  Registration: " + created.note())));
        lines.add(style.dim("  Closure/reopen events: "
                + entries.stream()
                        .filter(entry -> entry.event() == RoadEvent.CLOSED
                                || entry.event() == RoadEvent.REOPENED)
                        .count()));
        List<RoadHistoryEntry> recent = entries.stream().limit(2).toList();
        if (!recent.isEmpty()) {
            lines.add(style.secondary("  Recent history:"));
            for (RoadHistoryEntry entry : recent) {
                lines.add(style.dim("    " + entry.entryId() + " " + entry.event().name()
                        + " " + TuiFormats.timestamp(entry.occurredAt())
                        + (entry.note().isEmpty() ? "" : " — " + entry.note())));
            }
        }
        lines.add("");
        return lines;
    }

    static TuiScreen historyInfo(TuiContext context, String roadId, TuiTheme style) {
        return new InfoScreen(
                "Closure History " + roadId,
                () -> {
                    List<RoadHistoryEntry> entries = context.roads().historyFor(roadId);
                    List<String> lines = new ArrayList<>();
                    lines.add("Road " + roadId + " — full change history (" + entries.size() + " events)");
                    lines.add("");
                    if (entries.isEmpty()) {
                        lines.add("No history recorded for this road.");
                    }
                    for (RoadHistoryEntry entry : entries) {
                        lines.add(entry.entryId() + "  " + entry.event().name()
                                + "  " + TuiFormats.timestamp(entry.occurredAt()));
                        if (!entry.note().isEmpty()) {
                            lines.add("    " + entry.note());
                        }
                    }
                    return lines;
                },
                ScreenResult::pop,
                style);
    }

    // ------------------------------------------------------------------
    // Add Road form
    // ------------------------------------------------------------------

    static TuiScreen addForm(TuiContext context, TuiTheme style) {
        List<AreaCatalogEntry> catalog = context.roads().areas();
        List<FormField> fields = List.of(
                new ChoiceField<>("from", "Starting Area", true, catalog,
                        RoadScreens::areaLabel),
                new ChoiceField<>("to", "Destination Area", true, catalog,
                        RoadScreens::areaLabel),
                TextField.required("distance", "Distance (km)", FormValidators.positiveDecimal()),
                TextField.required("time", "Estimated Travel Time (min)",
                        FormValidators.positiveInteger()),
                new ChoiceField<>("type", "Road Type", true, ROAD_TYPES, type -> type),
                new ChoiceField<>("direction", "Direction", true,
                        List.of(false, true),
                        oneWay -> oneWay ? "One-way" : "Two-way (bidirectional)"),
                new ChoiceField<>("status", "Initial Status", true,
                        List.of(RoadStatus.OPEN, RoadStatus.CONGESTED,
                                RoadStatus.MAINTENANCE, RoadStatus.CLOSED),
                        RoadScreens::statusLabel),
                TextField.optional("traffic", "Traffic Weight",
                        FormValidators.optionalPositiveDecimal()),
                TextField.optional("note", "Note", null));

        return new FormScreen("Add Road", fields, form -> {
            AreaCatalogEntry from = form.choice("from");
            AreaCatalogEntry to = form.choice("to");
            if (from.id().equals(to.id())) {
                throw new IllegalArgumentException(
                        "Starting and destination areas must be different.");
            }
            double distance = Double.parseDouble(form.text("distance").trim());
            int minutes = form.integer("time");
            Double traffic = form.text("traffic").isBlank()
                    ? null
                    : Double.valueOf(form.text("traffic").trim());
            Road road = context.roads().addRoad(
                    CityArea.valueOf(from.id()),
                    CityArea.valueOf(to.id()),
                    distance,
                    minutes,
                    form.choice("status"),
                    traffic,
                    form.choice("direction"),
                    form.choice("type"),
                    form.text("note"));
            return ScreenResult.replace(ScreenSupport.success(
                    style,
                    "Road Registered",
                    "Road " + road.roadId() + " was added to the adjacency list.",
                    List.of(
                            road.startArea().displayName() + (road.oneWay() ? " → " : " ↔ ")
                                    + road.endArea().displayName(),
                            String.format(Locale.ROOT, "%.2f km, %d min",
                                    road.distanceKm(), road.travelTimeMinutes()),
                            "Road type: " + form.choice("type")
                                    + "  │  Direction: " + (road.oneWay() ? "one-way" : "two-way"),
                            "Status: " + road.status().name()
                                    + "  │  Traffic weight: " + (road.hasTrafficWeight()
                                            ? String.format(Locale.ROOT, "%.2f", road.trafficWeight())
                                            : "n/a"))));
        }, ScreenResult::pop, style);
    }

    // ------------------------------------------------------------------
    // Close / Reopen form
    // ------------------------------------------------------------------

    static TuiScreen statusForm(
            TuiContext context, String roadId, RoadStatus target, TuiTheme style) {
        RoadStatus desired = target != null ? target : statusOpposite(context, roadId);
        boolean closing = desired == RoadStatus.CLOSED;
        List<Road> candidates = context.roads().findAll().stream()
                .filter(road -> closing
                        ? road.status() != RoadStatus.CLOSED
                        : road.status() == RoadStatus.CLOSED)
                .toList();
        int initial = 0;
        if (roadId != null) {
            for (int index = 0; index < candidates.size(); index++) {
                if (candidates.get(index).roadId().equals(roadId)) {
                    initial = index;
                    break;
                }
            }
        }
        List<FormField> fields = List.of(
                new ChoiceField<>("road", closing ? "Road to Close" : "Closed Road to Reopen",
                        true, candidates, RoadScreens::roadLabel, initial),
                TextField.optional("note", closing ? "Closure Reason" : "Reopening Note", null));

        return new FormScreen(closing ? "Close Road" : "Reopen Road", fields, form -> {
            Road selected = form.choice("road");
            String note = form.text("note");
            return closing
                    ? ClosureScreens.closeWithConfirmation(context, selected, note, style)
                    : ClosureScreens.reopenAndNotify(context, selected.roadId(), note, style);
        }, ScreenResult::pop, style);
    }

    private static RoadStatus statusOpposite(TuiContext context, String roadId) {
        if (roadId == null) {
            return RoadStatus.CLOSED;
        }
        Road road = context.roads().findById(roadId).orElse(null);
        return road != null && road.status() == RoadStatus.CLOSED
                ? RoadStatus.OPEN
                : RoadStatus.CLOSED;
    }

    // ------------------------------------------------------------------
    // Update Road Information form
    // ------------------------------------------------------------------

    static TuiScreen updateForm(TuiContext context, String roadId, TuiTheme style) {
        List<Road> candidates = context.roads().findAll();
        Road initialRoad = roadId == null
                ? (candidates.isEmpty() ? null : candidates.get(0))
                : candidates.stream()
                        .filter(road -> road.roadId().equals(roadId))
                        .findFirst().orElse(null);
        int initialIndex = 0;
        if (initialRoad != null) {
            for (int index = 0; index < candidates.size(); index++) {
                if (candidates.get(index).roadId().equals(initialRoad.roadId())) {
                    initialIndex = index;
                    break;
                }
            }
        }
        List<RoadStatus> statuses = List.of(RoadStatus.values());
        int statusIndex = initialRoad == null ? 0 : statuses.indexOf(initialRoad.status());

        List<FormField> fields = List.of(
                new ChoiceField<>("road", "Road", true, candidates,
                        RoadScreens::roadLabel, initialIndex),
                new TextField("distance", "Distance (km)", true,
                        initialRoad == null ? "" : String.format(Locale.ROOT, "%.2f", initialRoad.distanceKm()),
                        FormValidators.positiveDecimal()),
                new TextField("time", "Estimated Travel Time (min)", true,
                        initialRoad == null ? "" : Integer.toString(initialRoad.travelTimeMinutes()),
                        FormValidators.positiveInteger()),
                new ChoiceField<>("status", "Road Status", true, statuses,
                        RoadScreens::statusLabel, Math.max(0, statusIndex)),
                new TextField("traffic", "Traffic Weight (blank = none)", false,
                        initialRoad == null || !initialRoad.hasTrafficWeight()
                                ? ""
                                : String.format(Locale.ROOT, "%.2f", initialRoad.trafficWeight()),
                        FormValidators.optionalPositiveDecimal()),
                TextField.optional("note", "Change Note", null));

        return new FormScreen("Update Road Information", fields, form -> {
            Road selected = form.choice("road");
            Double traffic = form.text("traffic").isBlank()
                    ? null
                    : Double.valueOf(form.text("traffic").trim());
            double distance = Double.parseDouble(form.text("distance").trim());
            int time = form.integer("time");
            RoadStatus status = form.choice("status");
            String note = form.text("note");
            if (status == RoadStatus.CLOSED && selected.status() != RoadStatus.CLOSED) {
                List<com.smartcity.domain.models.AmbulanceJourney> affected =
                        context.journeys().affectedByRoad(selected.roadId());
                if (!affected.isEmpty()) {
                    List<String> message = new ArrayList<>();
                    message.add("Updating road " + selected.roadId() + " to CLOSED affects "
                            + affected.size() + " active ambulance journey(s):");
                    for (com.smartcity.domain.models.AmbulanceJourney journey : affected) {
                        message.add("  • " + journey.journeyId() + " (emergency "
                                + journey.emergencyCallId() + ")");
                    }
                    message.add("Affected journeys will be rerouted automatically.");
                    return ScreenResult.replace(new ConfirmationScreen(
                            "Confirm Status Change",
                            message,
                            "Update & Reroute",
                            "Cancel",
                            false,
                            () -> updateAndNotify(context, selected.roadId(), distance, time,
                                    status, traffic, note, style),
                            ScreenResult::pop,
                            style));
                }
            }
            return updateAndNotify(context, selected.roadId(), distance, time,
                    status, traffic, note, style);
        }, ScreenResult::pop, style);
    }

    private static ScreenResult updateAndNotify(
            TuiContext context,
            String roadId,
            double distance,
            int time,
            RoadStatus status,
            Double traffic,
            String note,
            TuiTheme style) {
        com.smartcity.services.AmbulanceJourneyService.RoadUpdateOutcome outcome =
                context.journeys().updateRoad(roadId, distance, time, status, traffic, note);
        Road updated = outcome.road();
        List<String> details = new ArrayList<>();
        details.add(updated.startArea().displayName()
                + (updated.oneWay() ? " → " : " ↔ ")
                + updated.endArea().displayName());
        details.add(String.format(Locale.ROOT, "%.2f km, %d min",
                updated.distanceKm(), updated.travelTimeMinutes()));
        details.add("Status: " + updated.status().name()
                + "  │  Traffic weight: " + (updated.hasTrafficWeight()
                        ? String.format(Locale.ROOT, "%.2f", updated.trafficWeight())
                        : "n/a"));
        if (!outcome.reroutes().isEmpty()) {
            details.add("Active journeys rerouted: " + outcome.reroutes().size());
            for (com.smartcity.services.AmbulanceJourneyService.RerouteOutcome reroute
                    : outcome.reroutes()) {
                details.add(reroute.journey().journeyId()
                        + (reroute.alternativeFound() ? " rerouted to "
                                + JourneyScreens.routeLabel(context.roads().graph(),
                                        reroute.journey().currentRoute())
                                : " UNREACHABLE — no alternative route"));
            }
        }
        if (!outcome.restored().isEmpty()) {
            details.add("Unreachable journeys restored: " + outcome.restored().size());
        }
        if (!outcome.stillUnreachable().isEmpty()) {
            details.add("Still unreachable: " + outcome.stillUnreachable().size()
                    + " journey(s)");
        }
        details.add("Adjacency list and active routing were refreshed.");
        if (!outcome.stillUnreachable().isEmpty()) {
            return ScreenResult.replace(ScreenSupport.warning(
                    style, "Road Updated", "Road " + updated.roadId() + " was updated.", details));
        }
        return ScreenResult.replace(ScreenSupport.success(
                style, "Road Updated", "Road " + updated.roadId() + " was updated.", details));
    }

    // ------------------------------------------------------------------
    // Remove Road form
    // ------------------------------------------------------------------

    static TuiScreen removeForm(TuiContext context, String roadId, TuiTheme style) {
        List<Road> candidates = context.roads().findAll();
        int initial = 0;
        if (roadId != null) {
            for (int index = 0; index < candidates.size(); index++) {
                if (candidates.get(index).roadId().equals(roadId)) {
                    initial = index;
                    break;
                }
            }
        }
        ChoiceField<Road> choice = new ChoiceField<>(
                "road", "Road to Remove", true, candidates, RoadScreens::roadLabel, initial);
        return new FormScreen("Remove Road", List.of(choice), form -> {
            Road road = form.choice("road");
            return ScreenResult.replace(new ConfirmationScreen(
                    "Confirm Road Removal",
                    List.of(
                            "Remove " + road.roadId() + " ("
                                    + road.startArea().displayName() + " ↔ "
                                    + road.endArea().displayName() + ") permanently?",
                            "The road and its adjacency-list entries will be deleted."),
                    "Remove Road",
                    "Cancel",
                    false,
                    () -> {
                        context.roads().remove(road.roadId());
                        return ScreenResult.replace(ScreenSupport.success(
                                style,
                                "Road Removed",
                                "Road " + road.roadId() + " was removed from the network.",
                                List.of("Adjacency lists were rebuilt from persisted roads.")));
                    },
                    ScreenResult::pop,
                    style));
        }, ScreenResult::pop, style);
    }

    // ------------------------------------------------------------------
    // Formatting helpers
    // ------------------------------------------------------------------

    private static String areaLabel(AreaCatalogEntry area) {
        return area.displayName() + " [" + area.id() + "]";
    }

    private static String roadLabel(Road road) {
        return road.roadId() + "  " + road.startArea().displayName()
                + (road.oneWay() ? " → " : " ↔ ")
                + road.endArea().displayName() + "  [" + road.status() + "]";
    }

    private static String statusLabel(RoadStatus status) {
        return switch (status) {
            case OPEN -> "OPEN (active routing)";
            case CONGESTED -> "CONGESTED (active, heavy traffic)";
            case MAINTENANCE -> "MAINTENANCE (active, restricted)";
            case CLOSED -> "CLOSED (excluded from routing)";
        };
    }
}
