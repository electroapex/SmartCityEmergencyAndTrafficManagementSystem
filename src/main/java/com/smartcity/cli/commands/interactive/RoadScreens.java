package com.smartcity.cli.commands.interactive;

import com.smartcity.cli.formatters.TuiTheme;
import com.smartcity.domain.enums.CityArea;
import com.smartcity.domain.enums.RoadStatus;
import com.smartcity.domain.models.Road;

import java.util.List;
import java.util.Locale;

/**
 * Road Network Management screens.
 */
public final class RoadScreens {

    private RoadScreens() {
    }

    public static TuiScreen menu(TuiContext context) {
        TuiTheme style = ScreenSupport.style(context);
        return new MenuScreen("Road Network Management", List.of(
                MenuItem.of("Add Road", "Create a road between two Lahore areas with distance and travel time",
                        () -> ScreenResult.push(addForm(context, style))),
                MenuItem.of("View Roads", "View all road segments with pagination",
                        () -> ScreenResult.push(roadsTable(context, style))),
                MenuItem.of("Close Road", "Close a road segment to traffic",
                        () -> ScreenResult.push(closeForm(context, style))),
                MenuItem.of("Reopen Road", "Reopen a closed road segment",
                        () -> ScreenResult.push(reopenForm(context, style))),
                MenuItem.of("Back to Dashboard", "Return to the dashboard", ScreenResult::pop)
        ), ScreenResult::pop, style);
    }

    private static TuiScreen addForm(TuiContext context, TuiTheme style) {
        List<FormField> fields = List.of(
                new ChoiceField<>("from", "Starting Area", true,
                        List.of(CityArea.values()), CityArea::displayName),
                new ChoiceField<>("to", "Destination Area", true,
                        List.of(CityArea.values()), CityArea::displayName),
                TextField.required("distance", "Distance (km)", FormValidators.positiveDecimal()),
                TextField.required("time", "Travel Time (min)", FormValidators.positiveInteger()),
                new ChoiceField<>("direction", "Direction", true,
                        List.of(false, true), oneWay -> oneWay ? "one-way" : "two-way"),
                TextField.optional("traffic", "Traffic Weight",
                        FormValidators.optionalPositiveDecimal()));

        return new FormScreen("Add Road", fields, form -> {
            Double trafficWeight = form.text("traffic").isBlank()
                    ? null
                    : Double.valueOf(form.text("traffic").trim());
            Road road = context.roads().add(
                    form.choice("from"),
                    form.choice("to"),
                    Double.parseDouble(form.text("distance").trim()),
                    form.integer("time"),
                    form.choice("direction"),
                    trafficWeight);
            return ScreenResult.replace(ScreenSupport.success(
                    style,
                    "Road Registered",
                    "Road " + road.roadId() + " was added to the network.",
                    List.of(
                            road.startArea().displayName() + " → " + road.endArea().displayName(),
                            String.format(Locale.ROOT, "%.2f km, %d min", road.distanceKm(), road.travelTimeMinutes()),
                            "Direction: " + (road.oneWay() ? "one-way" : "two-way"))));
        }, ScreenResult::pop, style);
    }

    private static TuiScreen roadsTable(TuiContext context, TuiTheme style) {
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
                road -> ScreenResult.push(detail(road, style)),
                ScreenResult::pop,
                style);
    }

    private static TuiScreen closeForm(TuiContext context, TuiTheme style) {
        List<Road> candidates = context.roads().findAll().stream()
                .filter(road -> road.status() != RoadStatus.CLOSED)
                .toList();
        ChoiceField<Road> choice = new ChoiceField<>(
                "road", "Road", true, candidates, RoadScreens::roadLabel);
        return new FormScreen("Close Road", List.of(choice), form -> {
            Road road = form.choice("road");
            Road closed = context.roads().close(road.roadId());
            return ScreenResult.replace(ScreenSupport.success(
                    style,
                    "Road Closed",
                    "Road " + closed.roadId() + " is now CLOSED.",
                    List.of(closed.startArea().displayName() + " → " + closed.endArea().displayName())));
        }, ScreenResult::pop, style);
    }

    private static TuiScreen reopenForm(TuiContext context, TuiTheme style) {
        List<Road> candidates = context.roads().findAll().stream()
                .filter(road -> road.status() == RoadStatus.CLOSED)
                .toList();
        ChoiceField<Road> choice = new ChoiceField<>(
                "road", "Closed Road", true, candidates, RoadScreens::roadLabel);
        return new FormScreen("Reopen Road", List.of(choice), form -> {
            Road road = form.choice("road");
            Road reopened = context.roads().reopen(road.roadId());
            return ScreenResult.replace(ScreenSupport.success(
                    style,
                    "Road Reopened",
                    "Road " + reopened.roadId() + " is now OPEN.",
                    List.of(reopened.startArea().displayName() + " → " + reopened.endArea().displayName())));
        }, ScreenResult::pop, style);
    }

    private static TuiScreen detail(Road road, TuiTheme style) {
        return new InfoScreen(
                "Road " + road.roadId(),
                () -> List.of(
                        "Road ID:        " + road.roadId(),
                        "Start area:     " + road.startArea().displayName(),
                        "Destination:    " + road.endArea().displayName(),
                        "Distance:       " + String.format(Locale.ROOT, "%.2f km", road.distanceKm()),
                        "Travel time:    " + road.travelTimeMinutes() + " min",
                        "Status:         " + road.status(),
                        "Traffic weight: " + (road.hasTrafficWeight() ? road.trafficWeight() : "(none)"),
                        "Direction:      " + (road.oneWay() ? "one-way" : "two-way")),
                ScreenResult::pop,
                style);
    }

    private static String roadLabel(Road road) {
        return road.roadId() + "  " + road.startArea().displayName()
                + " → " + road.endArea().displayName() + "  [" + road.status() + "]";
    }
}
