package com.smartcity.cli.commands.interactive;

import com.smartcity.cli.formatters.TuiTheme;
import com.smartcity.domain.enums.TrafficPhase;
import com.smartcity.domain.models.TrafficSignal;
import com.smartcity.domain.models.TrafficTiming;

import java.util.List;

/**
 * Traffic Management screens.
 */
public final class TrafficScreens {

    private TrafficScreens() {
    }

    public static TuiScreen menu(TuiContext context) {
        TuiTheme style = ScreenSupport.style(context);
        return new MenuScreen("Traffic Management", List.of(
                MenuItem.of("View Traffic Signals", "Browse registered signals",
                        () -> ScreenResult.push(signalsTable(context, style))),
                MenuItem.of("Register Traffic Signal", "Add a signal and its green timing",
                        () -> ScreenResult.push(registerForm(context, style))),
                MenuItem.of("Optimize Traffic", "Signal optimization (planned)",
                        () -> ScreenResult.push(PlannedScreens.info(
                                "Optimize Traffic",
                                "Optimize green durations from vehicle and waiting-time measurements.",
                                List.of(
                                        "Run a balancing or adaptive optimization strategy",
                                        "Preview before/after waiting times",
                                        "Persist the optimized timing"),
                                "traffic",
                                style))),
                MenuItem.of("Compare Strategies", "Compare optimization strategies (planned)",
                        () -> ScreenResult.push(PlannedScreens.info(
                                "Compare Traffic Strategies",
                                "Compare two signal strategies on the same traffic snapshot.",
                                List.of(
                                        "Run two strategies over identical inputs",
                                        "Show waiting-time and throughput deltas",
                                        "Record the comparison for benchmarks"),
                                "traffic",
                                style))),
                MenuItem.of("Back to Dashboard", "Return to the dashboard", ScreenResult::pop)
        ), ScreenResult::pop, style);
    }

    private static TuiScreen signalsTable(TuiContext context, TuiTheme style) {
        return new TableScreen<>(
                "Traffic Signals",
                context.signals()::findAll,
                List.of(
                        TableColumn.of("ID", TrafficSignal::signalId),
                        TableColumn.of("Location", TrafficSignal::location),
                        TableColumn.of("Phase", signal -> signal.currentPhase().name()),
                        TableColumn.of("Vehicles", signal -> Integer.toString(signal.vehicleCount())),
                        TableColumn.of("Waiting", signal -> signal.waitingTimeSeconds() + "s"),
                        TableColumn.of("Green", signal -> signal.currentGreenSeconds()
                                + "s (" + signal.minimumGreenSeconds()
                                + "-" + signal.maximumGreenSeconds() + ")")),
                signal -> ScreenResult.push(detail(signal, style)),
                ScreenResult::pop,
                style);
    }

    private static TuiScreen registerForm(TuiContext context, TuiTheme style) {
        List<FormField> fields = List.of(
                TextField.required("location", "Location"),
                new ChoiceField<>("phase", "Current Phase", true,
                        List.of(TrafficPhase.values()), phase -> phase.name()),
                TextField.required("vehicles", "Vehicle Count", FormValidators.nonNegativeInteger()),
                TextField.required("waiting", "Waiting Time (s)", FormValidators.nonNegativeInteger()),
                TextField.required("minimum", "Minimum Green (s)", FormValidators.positiveInteger()),
                TextField.required("maximum", "Maximum Green (s)", FormValidators.positiveInteger()),
                TextField.required("current", "Current Green (s)", FormValidators.positiveInteger()));

        return new FormScreen("Register Traffic Signal", fields, form -> {
            TrafficTiming timing = new TrafficTiming(
                    form.integer("minimum"),
                    form.integer("maximum"),
                    form.integer("current"));
            TrafficSignal signal = context.signals().register(
                    form.text("location"),
                    form.choice("phase"),
                    form.integer("vehicles"),
                    Long.parseLong(form.text("waiting").trim()),
                    timing);
            return ScreenResult.replace(ScreenSupport.success(
                    style,
                    "Traffic Signal Registered",
                    "Signal " + signal.signalId() + " was registered.",
                    List.of(
                            "Location: " + signal.location(),
                            "Green: " + signal.currentGreenSeconds() + "s")));
        }, ScreenResult::pop, style);
    }

    private static TuiScreen detail(TrafficSignal signal, TuiTheme style) {
        return new InfoScreen(
                "Signal " + signal.signalId(),
                () -> List.of(
                        "Signal ID:       " + signal.signalId(),
                        "Location:        " + signal.location(),
                        "Current phase:   " + signal.currentPhase(),
                        "Vehicle count:   " + signal.vehicleCount(),
                        "Waiting time:    " + signal.waitingTimeSeconds() + "s",
                        "Average/vehicle: " + String.format("%.2f s",
                                signal.averageWaitingSecondsPerVehicle()),
                        "Minimum green:   " + signal.minimumGreenSeconds() + "s",
                        "Maximum green:   " + signal.maximumGreenSeconds() + "s",
                        "Current green:   " + signal.currentGreenSeconds() + "s"),
                ScreenResult::pop,
                style);
    }
}
