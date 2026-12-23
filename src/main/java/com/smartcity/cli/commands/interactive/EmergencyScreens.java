package com.smartcity.cli.commands.interactive;

import com.smartcity.algorithms.EmergencyMinHeap;
import com.smartcity.cli.formatters.TuiTheme;
import com.smartcity.common.exceptions.DomainRuleException;
import com.smartcity.common.exceptions.EntityNotFoundException;
import com.smartcity.common.exceptions.SmartCityException;
import com.smartcity.domain.enums.EmergencyPriority;
import com.smartcity.domain.enums.EmergencyStatus;
import com.smartcity.domain.models.EmergencyCall;
import com.smartcity.services.EmergencyDispatchService;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Emergency Dispatch Management screens, backed by the custom min-heap and the
 * existing emergency service/repository.
 */
public final class EmergencyScreens {

    private EmergencyScreens() {
    }

    public static TuiScreen menu(TuiContext context) {
        TuiTheme theme = ScreenSupport.style(context);
        return new MenuScreen(
                "Emergency Management",
                () -> overviewLines(context, theme),
                List.of(
                        MenuItem.of("Add Emergency Call", "Enter caller details, assign priority and insert into the dispatch min-heap",
                                () -> ScreenResult.push(addForm(context, theme))),
                        MenuItem.of("View Emergency Calls", "Browse all calls in pages and filter by status or priority",
                                () -> ScreenResult.push(filterForm(context, theme, false))),
                        MenuItem.of("Dispatch Next Emergency", "Review the next call, confirm dispatch and update its status",
                                () -> ScreenResult.push(dispatchScreen(context, theme))),
                        MenuItem.of("Cancel Emergency", "Find an emergency by ID, review details and cancel it",
                                () -> ScreenResult.push(cancelForm(context, theme))),
                        MenuItem.of("Emergency History", "Review past emergencies with pagination and filters",
                                () -> ScreenResult.push(filterForm(context, theme, true))),
                        MenuItem.of("Priority Queue Overview", "Inspect queue size, root element and heap array order",
                                () -> ScreenResult.push(priorityQueueOverview(context, theme))),
                        MenuItem.of("Heap Structure Inspection", "View node indices, parents, children and textual heap tree",
                                () -> ScreenResult.push(heapInspection(context, theme))),
                        MenuItem.of("Benchmark Analysis", "Measure actual heap vs. array queue run times on 100 to 10,000 calls",
                                () -> ScreenResult.push(new EmergencyBenchmarkScreen(theme))),
                        MenuItem.of("Return to Main Dashboard", "Back to the dashboard", ScreenResult::pop)),
                (item, index) -> switch (index) {
                    case 0 -> theme.successBadge("ADD ");
                    case 1 -> theme.infoBadge("LIST");
                    case 2 -> theme.warningBadge("GO  ");
                    case 3 -> theme.errorBadge("STOP");
                    case 4 -> theme.violet("HIST");
                    case 5 -> theme.accent("HEAP");
                    case 6 -> theme.teal("TREE");
                    case 7 -> theme.infoBadge("BENC");
                    default -> theme.dim("BACK");
                },
                ScreenResult::pop,
                theme);
    }

    private static List<String> overviewLines(TuiContext context, TuiTheme theme) {
        EmergencyDispatchService.EmergencyOverview overview = context.dispatches().overview();
        List<String> lines = new ArrayList<>();
        lines.add(theme.accent("◆  DISPATCH OVERVIEW"));
        lines.add("  Total: " + theme.bold(Integer.toString(overview.totalCalls()))
                + "   Pending: " + theme.warningBadge(Integer.toString(overview.pendingCalls()))
                + "   Dispatched: " + theme.successBadge(Integer.toString(overview.dispatchedCalls())));
        lines.add("  Queue: "
                + theme.red("CRITICAL " + overview.criticalQueued()) + "   "
                + theme.yellow("SERIOUS " + overview.seriousQueued()) + "   "
                + theme.green("NORMAL " + overview.normalQueued()));
        lines.add(theme.violet("◆  RECENTLY RECEIVED"));
        if (overview.recentCalls().isEmpty()) {
            lines.add("  No emergency calls yet.");
        } else {
            for (EmergencyCall call : overview.recentCalls()) {
                lines.add("  " + call.callId()
                        + "  " + renderPriority(theme, call.priority())
                        + "  " + TuiFormats.timestamp(call.createdAt())
                        + "  " + call.location());
            }
        }
        lines.add("");
        return lines;
    }

    private static TuiScreen addForm(TuiContext context, TuiTheme theme) {
        List<FormField> fields = List.of(
                TextField.required("caller", "Caller Name"),
                TextField.required("contact", "Contact Number", FormValidators.contactNumber()),
                TextField.required("description", "Emergency Description"),
                TextField.required("location", "Emergency Location"),
                new ChoiceField<>(
                        "priority", "Emergency Priority", true,
                        List.of(EmergencyPriority.values()),
                        priority -> priority.level() + " - " + priority.name()));

        return new FormScreen("Add Emergency Call", fields, form -> {
            EmergencyCall call = context.dispatches().addCall(
                    form.text("caller"),
                    form.text("contact"),
                    form.text("description"),
                    form.text("location"),
                    form.choice("priority"));
            return ScreenResult.replace(ScreenSupport.success(
                    theme,
                    "Emergency Registered",
                    "Emergency " + call.callId() + " was inserted into the dispatch queue.",
                    List.of(
                            "Priority: " + call.priority() + " (level " + call.priority().level() + ")",
                            "Arrival sequence: " + call.arrivalSequence(),
                            "Location: " + call.location())));
        }, ScreenResult::pop, theme);
    }

    private static TuiScreen filterForm(TuiContext context, TuiTheme theme, boolean history) {
        List<FormField> fields = List.of(
                new ChoiceField<>("status", "Status", true,
                        filterOptions(EmergencyStatus.values()), FilterOption::label),
                new ChoiceField<>("priority", "Priority", true,
                        filterOptions(EmergencyPriority.values()), FilterOption::label));

        return new FormScreen(
                history ? "Filter Emergency History" : "Filter Emergency Calls",
                fields,
                form -> {
                    FilterOption<EmergencyStatus> status = form.choice("status");
                    FilterOption<EmergencyPriority> priority = form.choice("priority");
                    return ScreenResult.push(callsTable(
                            context, theme, status.value(), priority.value(), history));
                },
                ScreenResult::pop,
                theme);
    }

    private static TuiScreen callsTable(
            TuiContext context,
            TuiTheme theme,
            EmergencyStatus status,
            EmergencyPriority priority,
            boolean history) {

        return new TableScreen<>(
                history ? "Emergency History" : "Emergency Calls",
                () -> (history ? context.dispatches().history() : context.dispatches().findAll())
                        .stream()
                        .filter(call -> status == null || call.status() == status)
                        .filter(call -> priority == null || call.priority() == priority)
                        .toList(),
                columns(theme),
                call -> ScreenResult.push(detail(call, theme)),
                ScreenResult::pop,
                theme);
    }

    private static TuiScreen dispatchScreen(TuiContext context, TuiTheme theme) {
        Optional<EmergencyCall> next = context.dispatches().peekNext();
        if (next.isEmpty()) {
            return new InfoScreen(
                    "Dispatch Next Emergency",
                    () -> List.of(
                            "The dispatch queue is empty.",
                            "",
                            "Add an emergency call first, or reopen a cancelled call."),
                    ScreenResult::pop,
                    theme);
        }

        EmergencyCall call = next.get();
        return new ConfirmationScreen(
                "Dispatch Next Emergency",
                describe(call),
                "Confirm Dispatch",
                "Cancel",
                false,
                () -> {
                    try {
                        EmergencyCall dispatched = context.dispatches().dispatchNext();
                        return ScreenResult.replace(ScreenSupport.success(
                                theme,
                                "Emergency Dispatched",
                                "Emergency " + dispatched.callId() + " was dispatched.",
                                List.of(
                                        "Status: " + dispatched.status(),
                                        "Priority: " + dispatched.priority(),
                                        "Location: " + dispatched.location())));
                    } catch (SmartCityException exception) {
                        return ScreenResult.replace(ScreenSupport.error(
                                theme, "Dispatch Failed", exception.getMessage(), List.of()));
                    }
                },
                ScreenResult::pop,
                theme);
    }

    private static TuiScreen cancelForm(TuiContext context, TuiTheme theme) {
        return new FormScreen(
                "Cancel Emergency",
                List.of(TextField.required("callId", "Emergency ID", FormValidators.identifier())),
                form -> {
                    String callId = form.text("callId");
                    EmergencyCall call = context.dispatches().findById(callId)
                            .orElseThrow(() -> new EntityNotFoundException(
                                    "Emergency '" + callId + "' was not found."));
                    if (call.status().isTerminal()) {
                        throw new DomainRuleException(
                                "Emergency '" + callId + "' is already " + call.status() + ".");
                    }
                    return ScreenResult.replace(new ConfirmationScreen(
                            "Cancel Emergency",
                            describe(call),
                            "Cancel Emergency",
                            "Keep Emergency",
                            false,
                            () -> {
                                try {
                                    EmergencyCall cancelled = context.dispatches().cancel(callId);
                                    return ScreenResult.replace(ScreenSupport.success(
                                            theme,
                                            "Emergency Cancelled",
                                            "Emergency " + cancelled.callId() + " was cancelled.",
                                            List.of(
                                                    "Status: " + cancelled.status(),
                                                    "Queue size: " + context.dispatches().queueSize())));
                                } catch (SmartCityException exception) {
                                    return ScreenResult.replace(ScreenSupport.error(
                                            theme, "Cancellation Failed", exception.getMessage(), List.of()));
                                }
                            },
                            ScreenResult::pop,
                            theme));
                },
                ScreenResult::pop,
                theme);
    }

    private static TuiScreen priorityQueueOverview(TuiContext context, TuiTheme theme) {
        return new InfoScreen(
                "Priority Queue Overview",
                () -> {
                    List<EmergencyCall> heap = context.dispatches().heapSnapshot();
                    List<String> lines = new ArrayList<>();
                    lines.add("Heap size: " + heap.size());
                    lines.add("Empty: " + (heap.isEmpty() ? "yes" : "no"));
                    lines.add("Root: " + (heap.isEmpty() ? "(none)" : shortDescription(heap.get(0))));
                    lines.add("");
                    lines.add("Heap array order:");
                    if (heap.isEmpty()) {
                        lines.add("  (empty)");
                    } else {
                        for (int index = 0; index < heap.size(); index++) {
                            lines.add("  [" + index + "] " + shortDescription(heap.get(index)));
                        }
                    }
                    return lines;
                },
                ScreenResult::pop,
                theme);
    }

    private static TuiScreen heapInspection(TuiContext context, TuiTheme theme) {
        return new InfoScreen(
                "Heap Structure Inspection",
                () -> {
                    List<EmergencyCall> heap = context.dispatches().heapSnapshot();
                    List<String> lines = new ArrayList<>();
                    if (heap.isEmpty()) {
                        lines.add("The heap is empty.");
                        return lines;
                    }

                    lines.add("Textual heap:");
                    lines.add("  " + shortDescription(heap.get(0)));
                    appendChildren(lines, heap, 0, "  ");
                    lines.add("");
                    lines.add("Index relationships:");
                    for (int index = 0; index < heap.size(); index++) {
                        lines.add("  [" + index + "] " + shortDescription(heap.get(index)));
                        lines.add("      parent: " + relation(heap, index == 0 ? -1 : EmergencyMinHeap.parentIndex(index)));
                        lines.add("      left:   " + relation(heap, EmergencyMinHeap.leftChildIndex(index)));
                        lines.add("      right:  " + relation(heap, EmergencyMinHeap.rightChildIndex(index)));
                    }
                    return lines;
                },
                ScreenResult::pop,
                theme);
    }

    private static void appendChildren(
            List<String> lines, List<EmergencyCall> heap, int parentIndex, String prefix) {
        int left = EmergencyMinHeap.leftChildIndex(parentIndex);
        int right = EmergencyMinHeap.rightChildIndex(parentIndex);
        boolean hasLeft = left < heap.size();
        boolean hasRight = right < heap.size();

        if (hasLeft) {
            boolean last = !hasRight;
            lines.add(prefix + (last ? "└─ " : "├─ ") + shortDescription(heap.get(left)));
            appendChildren(lines, heap, left, prefix + (last ? "   " : "│  "));
        }
        if (hasRight) {
            lines.add(prefix + "└─ " + shortDescription(heap.get(right)));
            appendChildren(lines, heap, right, prefix + "   ");
        }
    }

    private static String relation(List<EmergencyCall> heap, int index) {
        if (index < 0 || index >= heap.size()) {
            return "-";
        }
        return "[" + index + "] " + shortDescription(heap.get(index));
    }

    private static List<TableColumn<EmergencyCall>> columns(TuiTheme theme) {
        return List.of(
                TableColumn.of("Call ID", EmergencyCall::callId),
                TableColumn.of("Caller", EmergencyCall::callerName),
                TableColumn.of("Location", EmergencyCall::location),
                TableColumn.of("Priority", call -> renderPriority(theme, call.priority())),
                TableColumn.of("Description", EmergencyCall::description),
                TableColumn.of("Status", call -> call.status().name()),
                TableColumn.of("Arrival Time", call -> TuiFormats.timestamp(call.createdAt())));
    }

    private static TuiScreen detail(EmergencyCall call, TuiTheme theme) {
        return new InfoScreen(
                "Emergency " + call.callId(),
                () -> List.of(
                        "Call ID:        " + call.callId(),
                        "Caller:         " + call.callerName(),
                        "Contact:        " + call.contactNumber(),
                        "Description:    " + call.description(),
                        "Location:       " + call.location(),
                        "Priority:       " + call.priority() + " (level " + call.priority().level() + ")",
                        "Status:         " + call.status(),
                        "Arrival time:   " + TuiFormats.timestamp(call.createdAt()),
                        "Arrival seq:    " + call.arrivalSequence()),
                ScreenResult::pop,
                theme);
    }

    private static List<String> describe(EmergencyCall call) {
        return List.of(
                "Call ID:     " + call.callId(),
                "Caller:      " + call.callerName() + "  (" + call.contactNumber() + ")",
                "Location:    " + call.location(),
                "Priority:    " + call.priority() + " (level " + call.priority().level() + ")",
                "Description: " + call.description(),
                "Arrival:     " + TuiFormats.timestamp(call.createdAt())
                        + "  (sequence " + call.arrivalSequence() + ")");
    }

    private static String shortDescription(EmergencyCall call) {
        return call.callId()
                + "  " + call.priority().name() + "(" + call.priority().level() + ")"
                + "  seq=" + call.arrivalSequence()
                + "  " + call.status();
    }

    private static String renderPriority(TuiTheme theme, EmergencyPriority priority) {
        return switch (priority) {
            case CRITICAL -> theme.red(priority.name());
            case SERIOUS -> theme.yellow(priority.name());
            case NORMAL -> theme.green(priority.name());
        };
    }

    private static <T extends Enum<T>> List<FilterOption<T>> filterOptions(T[] values) {
        List<FilterOption<T>> options = new ArrayList<>();
        options.add(new FilterOption<>("All", null));
        for (T value : values) {
            options.add(new FilterOption<>(value.name(), value));
        }
        return List.copyOf(options);
    }

    private record FilterOption<T>(String label, T value) {
    }
}
