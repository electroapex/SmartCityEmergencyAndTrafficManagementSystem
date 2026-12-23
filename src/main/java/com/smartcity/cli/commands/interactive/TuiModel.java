package com.smartcity.cli.commands.interactive;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Deque;
import java.util.List;
import java.util.Locale;
import java.util.Objects;

/**
 * Navigation state for the command browser: current level, selection, search
 * filter, help overlay and status message. Deliberately free of terminal I/O.
 */
public final class TuiModel {

    private final NavNode root;
    private final Deque<Frame> stack = new ArrayDeque<>();
    private String searchQuery = "";
    private boolean searching;
    private boolean helpVisible;
    private String statusMessage = "";
    private int detailOffset;

    public TuiModel(NavNode root) {
        this.root = Objects.requireNonNull(root, "root");
        stack.push(new Frame(root));
    }

    public NavNode currentNode() {
        return stack.peek().node;
    }

    public List<NavNode> items() {
        List<NavNode> children = currentNode().children();
        if (searchQuery.isBlank()) {
            return children;
        }
        String needle = searchQuery.toLowerCase(Locale.ROOT);
        return children.stream()
                .filter(item -> item.name().toLowerCase(Locale.ROOT).contains(needle)
                        || item.description().toLowerCase(Locale.ROOT).contains(needle))
                .toList();
    }

    public int selectedIndex() {
        List<NavNode> items = items();
        if (items.isEmpty()) {
            return 0;
        }
        return Math.min(stack.peek().selectedIndex, items.size() - 1);
    }

    public NavNode selectedItem() {
        List<NavNode> items = items();
        return items.isEmpty() ? null : items.get(selectedIndex());
    }

    public void moveUp() {
        List<NavNode> items = items();
        if (items.isEmpty()) {
            return;
        }
        stack.peek().selectedIndex = Math.floorMod(selectedIndex() - 1, items.size());
        detailOffset = 0;
        statusMessage = "";
    }

    public void moveDown() {
        List<NavNode> items = items();
        if (items.isEmpty()) {
            return;
        }
        stack.peek().selectedIndex = Math.floorMod(selectedIndex() + 1, items.size());
        detailOffset = 0;
        statusMessage = "";
    }

    /**
     * Descends when the selection is a group. Returns true when navigation
     * changed level.
     */
    public boolean enter() {
        NavNode selected = selectedItem();
        if (selected == null) {
            return false;
        }
        if (!selected.hasChildren()) {
            statusMessage = "Use the shell to run this command; examples are shown on the right.";
            return false;
        }
        stack.push(new Frame(selected));
        searchQuery = "";
        searching = false;
        statusMessage = "";
        detailOffset = 0;
        return true;
    }

    public boolean back() {
        if (stack.size() <= 1) {
            return false;
        }
        stack.pop();
        searchQuery = "";
        searching = false;
        statusMessage = "";
        detailOffset = 0;
        return true;
    }

    public List<String> path() {
        List<String> names = new ArrayList<>();
        for (Frame frame : stack) {
            names.add(frame.node.name());
        }
        Collections.reverse(names);
        return List.copyOf(names);
    }

    public String breadcrumb() {
        return String.join(" > ", path());
    }

    public boolean atRoot() {
        return stack.size() == 1;
    }

    public void beginSearch() {
        searching = true;
        searchQuery = "";
        stack.peek().selectedIndex = 0;
        detailOffset = 0;
        statusMessage = "";
    }

    public void appendSearch(char character) {
        if (!searching || Character.isISOControl(character)) {
            return;
        }
        searchQuery += character;
        stack.peek().selectedIndex = 0;
        detailOffset = 0;
    }

    public void backspaceSearch() {
        if (!searching || searchQuery.isEmpty()) {
            return;
        }
        searchQuery = searchQuery.substring(0, searchQuery.length() - 1);
        stack.peek().selectedIndex = 0;
        detailOffset = 0;
    }

    public void commitSearch() {
        searching = false;
    }

    public void cancelSearch() {
        searching = false;
        searchQuery = "";
        stack.peek().selectedIndex = 0;
        detailOffset = 0;
    }

    public void clearSearch() {
        if (!searchQuery.isEmpty()) {
            searchQuery = "";
            stack.peek().selectedIndex = 0;
            detailOffset = 0;
        }
    }

    public boolean isSearching() {
        return searching;
    }

    public String searchQuery() {
        return searchQuery;
    }

    public boolean hasSearchQuery() {
        return !searchQuery.isBlank();
    }

    public void toggleHelp() {
        helpVisible = !helpVisible;
    }

    public boolean helpVisible() {
        return helpVisible;
    }

    public String statusMessage() {
        return statusMessage;
    }

    public void setStatusMessage(String message) {
        statusMessage = message == null ? "" : message;
    }

    public int detailOffset() {
        return detailOffset;
    }

    public void scrollDetails(int delta) {
        detailOffset = Math.max(0, detailOffset + delta);
    }

    private static final class Frame {
        private final NavNode node;
        private int selectedIndex;

        private Frame(NavNode node) {
            this.node = node;
        }
    }
}
