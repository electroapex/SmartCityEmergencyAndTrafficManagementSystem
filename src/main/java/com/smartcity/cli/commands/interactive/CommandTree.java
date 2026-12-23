package com.smartcity.cli.commands.interactive;

import picocli.CommandLine;
import picocli.CommandLine.Model.CommandSpec;

import java.util.List;
import java.util.Objects;

/**
 * Builds the TUI navigation tree from the Picocli command specification.
 */
public final class CommandTree {

    private CommandTree() {
    }

    public static NavNode from(CommandSpec spec) {
        Objects.requireNonNull(spec, "spec");
        List<NavNode> children = spec.subcommands().values().stream()
                .map(CommandLine::getCommandSpec)
                .filter(child -> !child.usageMessage().hidden())
                .map(CommandTree::from)
                .toList();
        String[] description = spec.usageMessage().description();
        return new NavNode(
                spec.name(),
                description.length == 0 ? "" : description[0],
                children);
    }

    /**
     * Resolves a node path (starting with the root name) back to its command.
     */
    public static CommandSpec resolve(CommandSpec root, List<String> path) {
        Objects.requireNonNull(root, "root");
        Objects.requireNonNull(path, "path");
        CommandSpec current = root;
        for (int index = 1; index < path.size(); index++) {
            CommandLine child = current.subcommands().get(path.get(index));
            if (child == null) {
                throw new IllegalArgumentException("Unknown command in path: " + path.get(index));
            }
            current = child.getCommandSpec();
        }
        return current;
    }
}
