package com.smartcity.cli.commands.interactive;

import com.smartcity.algorithms.SignalAllocation;
import com.smartcity.algorithms.TrafficOptimizationPlan;
import com.smartcity.cli.formatters.TuiTheme;
import com.smartcity.domain.enums.TrafficPhase;
import com.smartcity.domain.models.TrafficOptimizationRecord;
import com.smartcity.domain.models.TrafficSignal;
import com.smartcity.domain.models.TrafficTiming;

import java.util.ArrayList;
import java.util.List;

/**
 * Traffic Management &amp; Signal Optimization screens (Phase 11).
 */
public final class TrafficScreens {

    private TrafficScreens() {
    }

    public static TuiScreen menu(TuiContext context) {
        TuiTheme style = ScreenSupport.style(context);
        return new MenuScreen("Traffic Management", List.of(
                MenuItem.of("Register Traffic Signal",
                        "Register a signal with location, phase, vehicle count and cycle bounds",
                        () -> ScreenResult.push(registerForm(context, style))),
                MenuItem.of("View Traffic Signals",
                        "View traffic signals, phases, vehicle counts, waiting times and green timing",
                        () -> ScreenResult.push(signalsTable(context, style))),
                MenuItem.of("Update Vehicle Demand",
                        "Update vehicle count and observed waiting time for a signal",
                        () -> ScreenResult.push(updateDemandForm(context, style))),
                MenuItem.of("Configure Signal Timing",
                        "Update minimum, maximum, current green and cycle duration bounds",
                        () -> ScreenResult.push(configureTimingForm(context, style))),
                MenuItem.of("Run Greedy Optimization",
                        "Allocate green time by descending marginal waiting-time reduction",
                        () -> ScreenResult.push(greedyForm(context, style))),
                MenuItem.of("Run DP Optimization",
                        "Compute exact discretized optimal allocation with Dynamic Programming",
                        () -> ScreenResult.push(dpForm(context, style))),
                MenuItem.of("Compare Optimization Results",
                        "Compare Greedy and DP on identical signals and cycle constraints",
                        () -> ScreenResult.push(compareForm(context, style))),
                MenuItem.of("View Signal History",
                        "Inspect previous Greedy and DP optimization runs",
                        () -> ScreenResult.push(historyTable(context, style))),
                MenuItem.of("Return to Dashboard",
                        "Return to the main dashboard",
                        ScreenResult::pop)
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
                                + "-" + signal.maximumGreenSeconds() + ")"),
                        TableColumn.of("Cycle", signal -> signal.timing().cycleSeconds() + "s")),
                signal -> ScreenResult.push(detail(signal, style)),
                ScreenResult::pop,
                style);
    }

    private static TuiScreen registerForm(TuiContext context, TuiTheme style) {
        List<FormField> fields = List.of(
                TextField.required("location", "Location"),
                new ChoiceField<>("phase", "Current Phase", true,
                        List.of(TrafficPhase.values()), TrafficPhase::name),
                TextField.required("vehicles", "Vehicle Count", FormValidators.nonNegativeInteger()),
                TextField.required("waiting", "Waiting Time (s)", FormValidators.nonNegativeInteger()),
                TextField.required("minimum", "Minimum Green (s)", FormValidators.positiveInteger()),
                TextField.required("maximum", "Maximum Green (s)", FormValidators.positiveInteger()),
                TextField.required("current", "Current Green (s)", FormValidators.positiveInteger()),
                TextField.required("cycle", "Total Cycle Duration (s)", FormValidators.positiveInteger()));

        return new FormScreen("Register Traffic Signal", fields, form -> {
            TrafficTiming timing = new TrafficTiming(
                    form.integer("minimum"),
                    form.integer("maximum"),
                    form.integer("current"),
                    form.integer("cycle"));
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
                            "Green: " + signal.currentGreenSeconds() + "s",
                            "Cycle: " + signal.timing().cycleSeconds() + "s")));
        }, ScreenResult::pop, style);
    }

    private static TuiScreen updateDemandForm(TuiContext context, TuiTheme style) {
        List<FormField> fields = List.of(
                TextField.required("signalId", "Signal ID"),
                TextField.required("vehicles", "Vehicle Count", FormValidators.nonNegativeInteger()),
                TextField.required("waiting", "Waiting Time (s)", FormValidators.nonNegativeInteger()));

        return new FormScreen("Update Vehicle Demand", fields, form -> {
            TrafficSignal updated = context.signals().updateDemand(
                    form.text("signalId"),
                    form.integer("vehicles"),
                    Long.parseLong(form.text("waiting").trim()));
            return ScreenResult.replace(ScreenSupport.success(
                    style,
                    "Demand Updated",
                    "Signal " + updated.signalId() + " demand updated.",
                    List.of(
                            "Vehicles: " + updated.vehicleCount(),
                            "Waiting: " + updated.waitingTimeSeconds() + "s")));
        }, ScreenResult::pop, style);
    }

    private static TuiScreen configureTimingForm(TuiContext context, TuiTheme style) {
        List<FormField> fields = List.of(
                TextField.required("signalId", "Signal ID"),
                TextField.required("minimum", "Minimum Green (s)", FormValidators.positiveInteger()),
                TextField.required("maximum", "Maximum Green (s)", FormValidators.positiveInteger()),
                TextField.required("current", "Current Green (s)", FormValidators.positiveInteger()),
                TextField.required("cycle", "Total Cycle Duration (s)", FormValidators.positiveInteger()));

        return new FormScreen("Configure Signal Timing", fields, form -> {
            TrafficTiming timing = new TrafficTiming(
                    form.integer("minimum"),
                    form.integer("maximum"),
                    form.integer("current"),
                    form.integer("cycle"));
            TrafficSignal updated = context.signals().updateTiming(form.text("signalId"), timing);
            return ScreenResult.replace(ScreenSupport.success(
                    style,
                    "Timing Updated",
                    "Signal " + updated.signalId() + " timing updated.",
                    List.of(
                            "Green: " + updated.currentGreenSeconds() + "s ("
                                    + updated.minimumGreenSeconds() + "-"
                                    + updated.maximumGreenSeconds() + "s)",
                            "Cycle: " + updated.timing().cycleSeconds() + "s")));
        }, ScreenResult::pop, style);
    }

    private static TuiScreen greedyForm(TuiContext context, TuiTheme style) {
        List<FormField> fields = List.of(
                TextField.required("cycle", "Total Cycle Duration (s)", FormValidators.positiveInteger()));
        return new FormScreen("Greedy Traffic Optimization", fields, form -> {
            int cycle = form.integer("cycle");
            TrafficOptimizationPlan plan = context.signals().optimizeGreedy(cycle);
            return ScreenResult.replace(planResultScreen(plan, style));
        }, ScreenResult::pop, style);
    }

    private static TuiScreen dpForm(TuiContext context, TuiTheme style) {
        List<FormField> fields = List.of(
                TextField.required("cycle", "Total Cycle Duration (s)", FormValidators.positiveInteger()),
                TextField.required("step", "Time Step (s)", FormValidators.positiveInteger()));
        return new FormScreen("DP Traffic Optimization", fields, form -> {
            int cycle = form.integer("cycle");
            int step = form.integer("step");
            TrafficOptimizationPlan plan = context.signals().optimizeDynamic(cycle, step);
            return ScreenResult.replace(planResultScreen(plan, style));
        }, ScreenResult::pop, style);
    }

    private static TuiScreen compareForm(TuiContext context, TuiTheme style) {
        List<FormField> fields = List.of(
                TextField.required("cycle", "Total Cycle Duration (s)", FormValidators.positiveInteger()),
                TextField.required("step", "DP Time Step (s)", FormValidators.positiveInteger()));
        return new FormScreen("Compare Greedy vs DP", fields, form -> {
            int cycle = form.integer("cycle");
            int step = form.integer("step");
            List<TrafficSignal> signals = context.signals().findAll();
            TrafficOptimizationPlan greedy = context.signals().optimizeGreedy(signals, cycle, false);
            TrafficOptimizationPlan dp = context.signals().optimizeDynamic(signals, cycle, step, false);
            double diff = greedy.totalWaitingTimeSeconds() - dp.totalWaitingTimeSeconds();
            String winner = Math.abs(diff) < 1e-6 ? "Tie"
                    : diff > 0 ? "DP lower by " + String.format("%.2f s", diff)
                    : "Greedy lower by " + String.format("%.2f s", -diff);
            return ScreenResult.replace(new InfoScreen(
                    "Greedy vs DP Comparison",
                    () -> {
                        List<String> lines = new ArrayList<>();
                        lines.add("Signals:              " + signals.size());
                        lines.add("Cycle duration:       " + cycle + "s (DP step: " + step + "s)");
                        lines.add("Greedy waiting time:  " + String.format("%.2f s", greedy.totalWaitingTimeSeconds()));
                        lines.add("DP waiting time:      " + String.format("%.2f s", dp.totalWaitingTimeSeconds()));
                        lines.add("Difference:           " + winner);
                        lines.add("Greedy execution:     " + String.format("%.3f ms", greedy.executionTimeMillis()));
                        lines.add("DP execution:         " + String.format("%.3f ms", dp.executionTimeMillis()));
                        lines.add("DP states visited:    " + dp.dpStatesVisited());
                        lines.add("Greedy constraints:   " + (greedy.constraintsSatisfied() ? "SATISFIED" : "VIOLATED"));
                        lines.add("DP constraints:       " + (dp.constraintsSatisfied() ? "SATISFIED" : "VIOLATED"));
                        return lines;
                    },
                    ScreenResult::pop,
                    style));
        }, ScreenResult::pop, style);
    }

    private static TuiScreen historyTable(TuiContext context, TuiTheme style) {
        return new TableScreen<>(
                "Optimization History",
                context.signals()::optimizationHistory,
                List.of(
                        TableColumn.of("Run ID", TrafficOptimizationRecord::runId),
                        TableColumn.of("Method", TrafficOptimizationRecord::method),
                        TableColumn.of("Cycle", r -> r.cycleSeconds() + "s"),
                        TableColumn.of("Signals", r -> Integer.toString(r.signalCount())),
                        TableColumn.of("Waiting", r -> String.format("%.1fs", r.totalWaitingTimeSeconds())),
                        TableColumn.of("Saved", r -> String.format("%.1fs", r.waitingTimeReductionSeconds())),
                        TableColumn.of("Valid", r -> r.constraintsSatisfied() ? "YES" : "NO")),
                record -> ScreenResult.push(new InfoScreen(
                        "Optimization " + record.runId(),
                        () -> List.of(
                                "Run ID:         " + record.runId(),
                                "Method:         " + record.method(),
                                "Cycle:          " + record.cycleSeconds() + "s (used " + record.budgetUsedSeconds() + "s)",
                                "Signals:        " + record.signalCount(),
                                "Total vehicles: " + record.totalVehicles(),
                                "Baseline wait:  " + String.format("%.2f s", record.baselineWaitingTimeSeconds()),
                                "Optimized wait: " + String.format("%.2f s", record.totalWaitingTimeSeconds()),
                                "Saved:          " + String.format("%.2f s", record.waitingTimeReductionSeconds()),
                                "Execution:      " + String.format("%.3f ms", record.executionTimeNanos() / 1_000_000.0),
                                "Time step:      " + record.timeStepSeconds() + "s",
                                "Constraints:    " + (record.constraintsSatisfied() ? "SATISFIED" : "VIOLATED"),
                                "Computed at:    " + record.computedAt()),
                        ScreenResult::pop,
                        style)),
                ScreenResult::pop,
                style);
    }

    private static TuiScreen planResultScreen(TrafficOptimizationPlan plan, TuiTheme style) {
        return new InfoScreen(
                plan.method() + " Optimization Result",
                () -> {
                    List<String> lines = new ArrayList<>();
                    lines.add("Method:           " + plan.method());
                    lines.add("Cycle / Used:     " + plan.cycleSeconds() + "s / " + plan.budgetUsedSeconds() + "s");
                    lines.add("Baseline wait:    " + String.format("%.2f s", plan.baselineWaitingTimeSeconds()));
                    lines.add("Optimized wait:   " + String.format("%.2f s", plan.totalWaitingTimeSeconds()));
                    lines.add("Waiting saved:    " + String.format("%.2f s", plan.waitingTimeReductionSeconds()));
                    lines.add("Execution time:   " + String.format("%.3f ms", plan.executionTimeMillis()));
                    lines.add("Constraints:      " + (plan.constraintsSatisfied() ? "SATISFIED" : "VIOLATED"));
                    lines.add("");
                    for (SignalAllocation alloc : plan.allocations()) {
                        lines.add(String.format("%s (%s): %ds -> %ds  [wait %.1fs, cleared %d]",
                                alloc.signalId(),
                                alloc.phase(),
                                alloc.previousGreenSeconds(),
                                alloc.allocatedGreenSeconds(),
                                alloc.totalWaitingSeconds(),
                                alloc.vehiclesCleared()));
                    }
                    return lines;
                },
                ScreenResult::pop,
                style);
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
                        "Current green:   " + signal.currentGreenSeconds() + "s",
                        "Cycle duration:  " + signal.timing().cycleSeconds() + "s"),
                ScreenResult::pop,
                style);
    }
}
