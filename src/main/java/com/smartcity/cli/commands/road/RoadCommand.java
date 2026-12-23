package com.smartcity.cli.commands.road;

import com.smartcity.cli.ExitCodes;
import com.smartcity.cli.commands.BaseCommand;
import com.smartcity.cli.commands.GroupCommand;
import com.smartcity.cli.commands.PlannedCommand;
import com.smartcity.cli.commands.options.PagingOptions;
import com.smartcity.cli.formatters.Output;
import com.smartcity.cli.formatters.Table;
import com.smartcity.cli.validation.IdentifierConverter;
import com.smartcity.cli.validation.NonBlankStringConverter;
import com.smartcity.cli.validation.PositiveIntegerConverter;
import com.smartcity.domain.enums.CityArea;
import com.smartcity.domain.enums.RoadStatus;
import com.smartcity.domain.models.Road;
import com.smartcity.persistence.repositories.RoadRepository;
import picocli.CommandLine.Command;
import picocli.CommandLine.Mixin;
import picocli.CommandLine.Option;
import picocli.CommandLine.ParameterException;
import picocli.CommandLine.Parameters;

import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.concurrent.Callable;

@Command(
        name = "road",
        description = "Manage the city road network.",
        footer = {
                "Examples:",
                "  smartcity road list --status CLOSED",
                "  smartcity road add --from Gulberg --to DHA -d 1200",
                "  smartcity road close R-001 --reason \"Flooding\"",
                "  smartcity road reopen R-001"
        },
        subcommands = {
                RoadCommand.ListCommand.class,
                RoadCommand.Add.class,
                RoadCommand.Close.class,
                RoadCommand.Reopen.class
        })
public final class RoadCommand extends GroupCommand {

    @Command(
            name = "list",
            description = "List road segments and their current state.",
            footer = {
                    "Examples:",
                    "  smartcity road list",
                    "  smartcity road list --status CONGESTED --area GULBERG"
            })
    public static final class ListCommand extends BaseCommand implements Callable<Integer> {

        @Mixin
        private PagingOptions paging;

        @Option(names = {"-s", "--status"}, paramLabel = "STATUS",
                description = "Filter by road status: ${COMPLETION-CANDIDATES}.")
        private RoadStatus status;

        @Option(names = {"-a", "--area"}, paramLabel = "AREA",
                description = "Filter by city area: ${COMPLETION-CANDIDATES}.")
        private CityArea area;

        private final RoadRepository roadRepository;
        private final Output output;

        public ListCommand(RoadRepository roadRepository, Output output) {
            this.roadRepository = Objects.requireNonNull(roadRepository, "roadRepository");
            this.output = Objects.requireNonNull(output, "output");
        }

        @Override
        public Integer call() {
            List<Road> all = roadRepository.findAll();
            List<Road> visible = all.stream()
                    .filter(road -> status == null || road.status() == status)
                    .filter(road -> area == null
                            || road.startArea() == area
                            || road.endArea() == area)
                    .skip(paging.offset())
                    .limit(paging.limit())
                    .toList();

            if (visible.isEmpty()) {
                output.empty(all.isEmpty() ? "roads" : "matching roads");
                return ExitCodes.OK;
            }

            output.heading("Road network");
            Table.Builder table = Table.builder(
                    "ID", "From", "To", "Distance", "Time", "Status", "Traffic", "Direction");
            for (Road road : visible) {
                table.row(
                        road.roadId(),
                        road.startArea().displayName(),
                        road.endArea().displayName(),
                        String.format(Locale.ROOT, "%.1f km", road.distanceKm()),
                        road.travelTimeMinutes() + " min",
                        renderStatus(road.status()),
                        road.hasTrafficWeight()
                                ? String.format(Locale.ROOT, "%.2f", road.trafficWeight())
                                : "-",
                        road.oneWay() ? "one-way" : "two-way");
            }
            output.table(table.build());
            output.println("Showing " + visible.size() + " of " + all.size() + " road(s).");
            return ExitCodes.OK;
        }

        private String renderStatus(RoadStatus value) {
            return switch (value) {
                case OPEN -> output.style().green(value.name());
                case CONGESTED -> output.style().yellow(value.name());
                case CLOSED -> output.style().red(value.name());
                case MAINTENANCE -> output.style().cyan(value.name());
            };
        }
    }

    @Command(
            name = "add",
            description = "Add a road segment to the network.",
            footer = {
                    "Examples:",
                    "  smartcity road add --from Main --to Plaza -d 850",
                    "  smartcity road add --from A --to B -d 1200 -s 60 -l 4 -a JOHAR_TOWN"
            })
    public static final class Add extends PlannedCommand {

        @Option(names = "--from", required = true, paramLabel = "PLACE",
                converter = NonBlankStringConverter.class, description = "Starting point of the segment.")
        private String from;

        @Option(names = "--to", required = true, paramLabel = "PLACE",
                converter = NonBlankStringConverter.class, description = "Ending point of the segment.")
        private String to;

        @Option(names = {"-d", "--distance-m"}, required = true, paramLabel = "METERS",
                converter = PositiveIntegerConverter.class, description = "Segment length in meters.")
        private int distanceMeters;

        @Option(names = {"-s", "--speed-limit"}, paramLabel = "KMH", defaultValue = "50",
                converter = PositiveIntegerConverter.class,
                description = "Speed limit in km/h (default: ${DEFAULT-VALUE}).")
        private int speedLimit;

        @Option(names = {"-l", "--lanes"}, paramLabel = "N", defaultValue = "2",
                converter = PositiveIntegerConverter.class,
                description = "Number of lanes (default: ${DEFAULT-VALUE}).")
        private int lanes;

        @Option(names = {"-a", "--area"}, paramLabel = "AREA",
                description = "City area: ${COMPLETION-CANDIDATES}.")
        private CityArea area;

        @Override
        public Integer call() {
            if (from.equalsIgnoreCase(to)) {
                throw new ParameterException(spec.commandLine(), "--from and --to must name different places");
            }
            return unavailable();
        }
    }

    @Command(
            name = "close",
            description = "Close a road segment.",
            footer = {
                    "Examples:",
                    "  smartcity road close R-001",
                    "  smartcity road close R-001 --reason \"Flooding\" --force"
            })
    public static final class Close extends PlannedCommand {

        @Parameters(index = "0", paramLabel = "ROAD_ID", converter = IdentifierConverter.class,
                description = "Road segment identifier, for example R-001.")
        private String roadId;

        @Option(names = {"-r", "--reason"}, paramLabel = "TEXT",
                converter = NonBlankStringConverter.class, description = "Reason for closing the road.")
        private String reason;

        @Option(names = "--force", description = "Close even if active traffic is detected.")
        private boolean force;
    }

    @Command(
            name = "reopen",
            description = "Reopen a closed road segment.",
            footer = {
                    "Examples:",
                    "  smartcity road reopen R-001",
                    "  smartcity road reopen R-001 --note \"Repairs complete\""
            })
    public static final class Reopen extends PlannedCommand {

        @Parameters(index = "0", paramLabel = "ROAD_ID", converter = IdentifierConverter.class,
                description = "Road segment identifier, for example R-001.")
        private String roadId;

        @Option(names = {"-n", "--note"}, paramLabel = "TEXT",
                converter = NonBlankStringConverter.class, description = "Reopening note.")
        private String note;
    }
}
