package com.smartcity.cli.commands;

import picocli.CommandLine.Model.CommandSpec;
import picocli.CommandLine.Option;
import picocli.CommandLine.Spec;

/**
 * Common state and options inherited by every command in the tree.
 *
 * <p>Picocli discovers annotated fields in superclasses, so every command
 * automatically gets help support and access to its own {@link CommandSpec}.</p>
 */
public abstract class BaseCommand {

    @Spec
    protected CommandSpec spec;

    @Option(names = {"-h", "--help"}, usageHelp = true, description = "Show this help message and exit.")
    protected boolean helpRequested;
}
