package com.smartcity.cli;

import com.smartcity.cli.commands.BaseCommand;
import com.smartcity.cli.commands.ConsoleLauncher;
import com.smartcity.cli.commands.algorithms.AlgorithmsCommand;
import com.smartcity.cli.commands.benchmark.BenchmarkCommand;
import com.smartcity.cli.commands.cache.CacheCommand;
import com.smartcity.cli.commands.communication.CommunicationCommand;
import com.smartcity.cli.commands.data.DataCommand;
import com.smartcity.cli.commands.emergency.EmergencyCommand;
import com.smartcity.cli.commands.hospital.HospitalCommand;
import com.smartcity.cli.commands.interactive.InteractiveCommand;
import com.smartcity.cli.commands.road.RoadCommand;
import com.smartcity.cli.commands.route.RouteCommand;
import com.smartcity.cli.commands.system.SystemCommand;
import com.smartcity.cli.commands.traffic.TrafficCommand;
import com.smartcity.cli.formatters.Output;
import com.smartcity.cli.formatters.TuiTheme;
import com.smartcity.common.exceptions.InteractiveException;
import picocli.CommandLine;
import picocli.CommandLine.Command;
import picocli.CommandLine.Option;
import picocli.CommandLine.ScopeType;

import java.util.Objects;
import java.util.concurrent.Callable;

/**
 * Root of the command tree. Picocli composes every group as a subcommand, so
 * the CLI can grow without changing the bootstrap.
 */
@Command(
        name = "smartcity",
        header = "SmartCity Command Center",
        versionProvider = VersionProvider.class,
        description = "Smart City Emergency & Traffic Management System",
        synopsisSubcommandLabel = "COMMAND",
        footer = {
                "Examples:",
                "  smartcity system status",
                "  smartcity emergency list",
                "  smartcity hospital list",
                "  smartcity road list",
                "  smartcity route dijkstra --from NODE-01 --to NODE-09",
                "  smartcity communication encode \"Unit 7 to base\"",
                "  smartcity traffic status",
                "  smartcity cache status",
                "  smartcity algorithms visualize --structure HEAP",
                "  smartcity benchmark run --algorithm dijkstra",
                "  smartcity data backup",
                "  smartcity interactive"
        },
        subcommands = {
                SystemCommand.class,
                EmergencyCommand.class,
                HospitalCommand.class,
                RoadCommand.class,
                RouteCommand.class,
                CommunicationCommand.class,
                TrafficCommand.class,
                CacheCommand.class,
                AlgorithmsCommand.class,
                BenchmarkCommand.class,
                DataCommand.class,
                InteractiveCommand.class
        })
public final class RootCommand extends BaseCommand implements Callable<Integer> {

    private final Output output;
    private final ConsoleLauncher consoleLauncher;

    public RootCommand(Output output, ConsoleLauncher consoleLauncher) {
        this.output = Objects.requireNonNull(output, "output");
        this.consoleLauncher = Objects.requireNonNull(consoleLauncher, "consoleLauncher");
    }

    @Option(names = {"-V", "--version"}, versionHelp = true, description = "Print version information and exit.")
    private boolean versionRequested;

    @Option(
            names = {"-v", "--verbose"},
            scope = ScopeType.INHERIT,
            description = "Enable verbose diagnostics and an execution summary.")
    private boolean verbose;

    @Option(
            names = "--no-color",
            scope = ScopeType.INHERIT,
            description = "Disable ANSI colors for this invocation.")
    private boolean noColor;

    /**
     * Applies root-level options after parsing and before command execution.
     */
    public void applyGlobalOptions() {
        if (noColor) {
            output.setColorEnabled(false);
            spec.commandLine().setColorScheme(TuiTheme.helpColorScheme(false));
        }
        output.setVerbose(verbose);
    }

    @Override
    public Integer call() {
        try {
            return consoleLauncher.launch();
        } catch (InteractiveException exception) {
            output.warning(exception.getMessage());
            spec.commandLine().usage(output.out());
            return ExitCodes.OK;
        }
    }
}
