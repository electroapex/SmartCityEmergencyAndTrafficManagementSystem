package com.smartcity.cli.commands;

import com.smartcity.cli.ExitCodes;

import java.util.concurrent.Callable;

/**
 * Base for commands that only group subcommands. Invoked without a
 * subcommand, it prints its own usage help.
 */
public abstract class GroupCommand extends BaseCommand implements Callable<Integer> {

    @Override
    public Integer call() {
        spec.commandLine().usage(spec.commandLine().getOut());
        return ExitCodes.OK;
    }
}
