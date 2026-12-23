package com.smartcity.cli.commands.interactive;

import com.smartcity.cli.ExitCodes;
import com.smartcity.cli.commands.BaseCommand;
import com.smartcity.cli.commands.CommandRunner;
import com.smartcity.cli.formatters.Output;
import picocli.CommandLine.Command;

import java.util.Objects;
import java.util.concurrent.Callable;

@Command(
        name = "interactive",
        description = "Launch the full-screen command browser.",
        footer = {
                "Examples:",
                "  smartcity interactive",
                "  smartcity --no-color interactive"
        })
public final class InteractiveCommand extends BaseCommand implements Callable<Integer> {

    private final Output output;
    private final CommandRunner commandRunner;

    public InteractiveCommand(Output output, CommandRunner commandRunner) {
        this.output = Objects.requireNonNull(output, "output");
        this.commandRunner = Objects.requireNonNull(commandRunner, "commandRunner");
    }

    @Override
    public Integer call() {
        new TuiApplication(spec.root(), output, commandRunner).run();
        return ExitCodes.OK;
    }
}
