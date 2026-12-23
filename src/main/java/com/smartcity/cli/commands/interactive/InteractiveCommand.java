package com.smartcity.cli.commands.interactive;

import com.smartcity.cli.commands.BaseCommand;
import com.smartcity.cli.commands.ConsoleLauncher;
import picocli.CommandLine.Command;

import java.util.Objects;
import java.util.concurrent.Callable;

@Command(
        name = "interactive",
        description = "Launch the interactive command center.",
        footer = {
                "Examples:",
                "  smartcity interactive",
                "  smartcity --no-color interactive"
        })
public final class InteractiveCommand extends BaseCommand implements Callable<Integer> {

    private final ConsoleLauncher consoleLauncher;

    public InteractiveCommand(ConsoleLauncher consoleLauncher) {
        this.consoleLauncher = Objects.requireNonNull(consoleLauncher, "consoleLauncher");
    }

    @Override
    public Integer call() {
        return consoleLauncher.launch();
    }
}
