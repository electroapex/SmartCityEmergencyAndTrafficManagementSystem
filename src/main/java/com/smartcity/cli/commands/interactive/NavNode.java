package com.smartcity.cli.commands.interactive;

import java.util.List;
import java.util.Objects;

/**
 * Immutable node in the navigable command tree.
 */
public record NavNode(String name, String description, List<NavNode> children) {

    public NavNode {
        name = Objects.requireNonNull(name, "name");
        description = description == null ? "" : description;
        children = List.copyOf(Objects.requireNonNull(children, "children"));
    }

    public boolean hasChildren() {
        return !children.isEmpty();
    }

    public boolean isLeaf() {
        return !hasChildren();
    }
}
