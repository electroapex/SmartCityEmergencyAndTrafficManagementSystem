package com.smartcity.cli.commands.emergency;

import com.smartcity.cli.ExitCodes;
import com.smartcity.cli.commands.BaseCommand;
import com.smartcity.cli.commands.GroupCommand;
import com.smartcity.cli.commands.PlannedCommand;
import com.smartcity.cli.commands.options.PagingOptions;
import com.smartcity.cli.formatters.Output;
import com.smartcity.cli.formatters.Table;
import com.smartcity.cli.validation.IdentifierConverter;
import com.smartcity.cli.validation.IsoDateConverter;
import com.smartcity.cli.validation.NonBlankStringConverter;
import com.smartcity.domain.enums.EmergencyPriority;
import com.smartcity.domain.enums.EmergencyStatus;
import com.smartcity.domain.enums.EmergencyType;
import com.smartcity.domain.models.EmergencyCall;
import com.smartcity.persistence.repositories.EmergencyRepository;
import picocli.CommandLine.Command;
import picocli.CommandLine.Mixin;
import picocli.CommandLine.Option;
import picocli.CommandLine.Parameters;

import java.time.LocalDate;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.Callable;

@Command(
        name = "emergency",
        description = "Manage emergency incidents, dispatch and history.",
        footer = {
                "Examples:",
                "  smartcity emergency add -t MEDICAL -l \"Main St 12\" -p SERIOUS",
                "  smartcity emergency list --status PENDING",
                "  smartcity emergency dispatch EM-1 --unit AMB-7",
                "  smartcity emergency cancel EM-1 --reason \"Duplicate\"",
                "  smartcity emergency history --since 2026-12-01"
        },
        subcommands = {
                EmergencyCommand.Add.class,
                EmergencyCommand.ListCommand.class,
                EmergencyCommand.Dispatch.class,
                EmergencyCommand.Cancel.class,
                EmergencyCommand.History.class
        })
public final class EmergencyCommand extends GroupCommand {

    @Command(
            name = "add",
            description = "Register a new emergency incident.",
            footer = {
                    "Examples:",
                    "  smartcity emergency add -t MEDICAL -l \"Main St 12\" -p SERIOUS",
                    "  smartcity emergency add -t FIRE -l \"Harbor Rd\" -p CRITICAL"
            })
    public static final class Add extends PlannedCommand {

        @Option(
                names = {"-t", "--type"},
                required = true,
                paramLabel = "TYPE",
                description = "Emergency type: ${COMPLETION-CANDIDATES}.")
        private EmergencyType type;

        @Option(
                names = {"-p", "--priority"},
                paramLabel = "PRIORITY",
                defaultValue = "NORMAL",
                description = "Priority level: ${COMPLETION-CANDIDATES} (default: ${DEFAULT-VALUE}).")
        private EmergencyPriority priority;

        @Option(
                names = {"-l", "--location"},
                required = true,
                paramLabel = "TEXT",
                converter = NonBlankStringConverter.class,
                description = "Free-text incident location.")
        private String location;

        @Option(
                names = "--caller",
                paramLabel = "TEXT",
                converter = NonBlankStringConverter.class,
                description = "Caller name or reporting unit.")
        private String caller;
    }

    @Command(
            name = "list",
            description = "List active and recent emergencies.",
            footer = {
                    "Examples:",
                    "  smartcity emergency list",
                    "  smartcity emergency list --status PENDING --priority CRITICAL --limit 5"
            })
    public static final class ListCommand extends BaseCommand implements Callable<Integer> {

        @Mixin
        private PagingOptions paging;

        @Option(
                names = {"-s", "--status"},
                paramLabel = "STATUS",
                description = "Filter by status: ${COMPLETION-CANDIDATES}.")
        private EmergencyStatus status;

        @Option(
                names = {"-p", "--priority"},
                paramLabel = "PRIORITY",
                description = "Filter by priority: ${COMPLETION-CANDIDATES}.")
        private EmergencyPriority priority;

        private final EmergencyRepository emergencyRepository;
        private final Output output;

        public ListCommand(EmergencyRepository emergencyRepository, Output output) {
            this.emergencyRepository = Objects.requireNonNull(emergencyRepository, "emergencyRepository");
            this.output = Objects.requireNonNull(output, "output");
        }

        @Override
        public Integer call() {
            List<EmergencyCall> all = emergencyRepository.findAll();
            List<EmergencyCall> visible = all.stream()
                    .filter(call -> status == null || call.status() == status)
                    .filter(call -> priority == null || call.priority() == priority)
                    .skip(paging.offset())
                    .limit(paging.limit())
                    .toList();

            if (visible.isEmpty()) {
                output.empty(all.isEmpty() ? "emergency calls" : "matching emergency calls");
                return ExitCodes.OK;
            }

            output.heading("Emergency calls");
            Table.Builder table = Table.builder(
                    "ID", "Priority", "Status", "Location", "Caller", "Created");
            for (EmergencyCall call : visible) {
                table.row(
                        call.callId(),
                        renderPriority(call.priority()),
                        call.status().name(),
                        call.location(),
                        call.callerName(),
                        call.createdAt().toString());
            }
            output.table(table.build());
            output.println("Showing " + visible.size() + " of " + all.size() + " emergency call(s).");
            return ExitCodes.OK;
        }

        private String renderPriority(EmergencyPriority value) {
            return switch (value) {
                case CRITICAL -> output.style().red(value.name());
                case SERIOUS -> output.style().yellow(value.name());
                case NORMAL -> output.style().green(value.name());
            };
        }
    }

    @Command(
            name = "dispatch",
            description = "Dispatch available units to an emergency.",
            footer = {
                    "Examples:",
                    "  smartcity emergency dispatch EM-001",
                    "  smartcity emergency dispatch EM-1 --unit AMB-7 --priority SERIOUS"
            })
    public static final class Dispatch extends PlannedCommand {

        @Parameters(
                index = "0",
                paramLabel = "EMERGENCY_ID",
                converter = IdentifierConverter.class,
                description = "Emergency identifier, for example EM-001.")
        private String emergencyId;

        @Option(
                names = {"-u", "--unit"},
                paramLabel = "UNIT_ID",
                converter = IdentifierConverter.class,
                description = "Specific response unit to dispatch.")
        private String unitId;

        @Option(
                names = {"-p", "--priority"},
                paramLabel = "PRIORITY",
                description = "Override the incident priority: ${COMPLETION-CANDIDATES}.")
        private EmergencyPriority priority;
    }

    @Command(
            name = "cancel",
            description = "Cancel an active emergency.",
            footer = {
                    "Examples:",
                    "  smartcity emergency cancel EM-001",
                    "  smartcity emergency cancel EM-001 --reason \"Duplicate report\""
            })
    public static final class Cancel extends PlannedCommand {

        @Parameters(
                index = "0",
                paramLabel = "EMERGENCY_ID",
                converter = IdentifierConverter.class,
                description = "Emergency identifier, for example EM-001.")
        private String emergencyId;

        @Option(
                names = {"-r", "--reason"},
                paramLabel = "TEXT",
                converter = NonBlankStringConverter.class,
                description = "Reason for cancellation.")
        private String reason;
    }

    @Command(
            name = "history",
            description = "Show resolved and cancelled emergency history.",
            footer = {
                    "Examples:",
                    "  smartcity emergency history",
                    "  smartcity emergency history --since 2026-12-01 --status COMPLETED"
            })
    public static final class History extends PlannedCommand {

        @Mixin
        private PagingOptions paging;

        @Option(
                names = {"-s", "--status"},
                paramLabel = "STATUS",
                description = "Filter by final status: ${COMPLETION-CANDIDATES}.")
        private EmergencyStatus status;

        @Option(
                names = "--since",
                paramLabel = "DATE",
                converter = IsoDateConverter.class,
                description = "Only incidents on or after this ISO-8601 date.")
        private LocalDate since;
    }
}
