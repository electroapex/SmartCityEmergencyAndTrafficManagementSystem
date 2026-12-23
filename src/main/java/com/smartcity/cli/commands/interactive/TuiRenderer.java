package com.smartcity.cli.commands.interactive;

import com.smartcity.common.utilities.AnsiStyle;
import com.smartcity.common.utilities.AppVersion;
import com.smartcity.common.utilities.TextWidth;
import picocli.CommandLine.Help;
import picocli.CommandLine.Model.CommandSpec;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.function.Function;

/**
 * Renders the full-screen command browser as a string. Keeping rendering pure
 * (no terminal access) makes the layout easy to inspect and test.
 */
public final class TuiRenderer {

    private static final String NEW_LINE = System.lineSeparator();
    private static final int MIN_WIDTH = 80;
    private static final int MIN_HEIGHT = 20;

    private final AnsiStyle style;

    public TuiRenderer(AnsiStyle style) {
        this.style = Objects.requireNonNull(style, "style");
    }

    public String render(TuiModel model, CommandSpec rootSpec, int width, int height) {
        Objects.requireNonNull(model, "model");
        Objects.requireNonNull(rootSpec, "rootSpec");

        if (width < MIN_WIDTH || height < MIN_HEIGHT) {
            return "Terminal too small: " + width + "x" + height
                    + ". Need at least " + MIN_WIDTH + "x" + MIN_HEIGHT + "." + NEW_LINE;
        }

        int innerWidth = width - 2;
        int leftWidth = Math.max(28, (int) Math.round((width - 3) * 0.35));
        int rightWidth = width - 3 - leftWidth;
        int bodyHeight = height - 8;

        List<String> lines = new ArrayList<>();
        lines.add(style.dim(border('┌', '─', '┐', width)));
        lines.add(headerLine(
                AppVersion.APPLICATION_NAME + " " + AppVersion.version(), innerWidth, style::bold));
        lines.add(headerLine(model.breadcrumb(), innerWidth, style::yellow));
        lines.add(style.dim(separator(width)));
        lines.addAll(bodyLines(model, rootSpec, leftWidth, rightWidth, bodyHeight));
        lines.add(style.dim(separator(width)));
        lines.add(headerLine(statusText(model), innerWidth, style::dim));
        lines.add(headerLine(footerText(), innerWidth, style::dim));
        lines.add(style.dim(border('└', '─', '┘', width)));
        return String.join(NEW_LINE, lines) + NEW_LINE;
    }

    private List<String> bodyLines(
            TuiModel model,
            CommandSpec rootSpec,
            int leftWidth,
            int rightWidth,
            int bodyHeight) {

        List<String> lines = new ArrayList<>();
        lines.add(twoPaneHeader("Commands", "Details", leftWidth, rightWidth));

        int contentHeight = Math.max(0, bodyHeight - 1);
        List<NavNode> items = model.items();
        int selected = model.selectedIndex();
        int windowStart = windowStart(items.size(), selected, contentHeight);
        List<String> details = detailLines(model, rootSpec, rightWidth, contentHeight);

        for (int row = 0; row < contentHeight; row++) {
            int itemIndex = windowStart + row;
            String left;
            if (itemIndex < items.size()) {
                NavNode item = items.get(itemIndex);
                String marker = itemIndex == selected ? ">" : " ";
                String suffix = item.hasChildren() ? "/" : "";
                String plain = truncate(marker + " " + item.name() + suffix, leftWidth);
                String padded = TextWidth.padRight(plain, leftWidth);
                left = itemIndex == selected ? style.cyan(padded) : padded;
            } else {
                left = " ".repeat(leftWidth);
            }
            String right = TextWidth.padRight(details.get(row), rightWidth);
            lines.add(style.dim("│") + left + style.dim("│") + right + style.dim("│"));
        }
        return lines;
    }

    private List<String> detailLines(
            TuiModel model, CommandSpec rootSpec, int rightWidth, int height) {

        if (model.helpVisible()) {
            return fit(wrapAll(helpText(), rightWidth), height, model.detailOffset());
        }

        List<String> selectedPath = new ArrayList<>(model.path());
        NavNode selected = model.selectedItem();
        if (selected != null) {
            selectedPath.add(selected.name());
        }
        CommandSpec details = CommandTree.resolve(rootSpec, selectedPath);
        String usage = details.commandLine().getUsageMessage(
                Help.defaultColorScheme(Help.Ansi.OFF));
        return fit(wrapAll(usage, rightWidth), height, model.detailOffset());
    }

    private static List<String> fit(List<String> lines, int height, int offset) {
        if (height <= 0) {
            return List.of();
        }
        int maxOffset = Math.max(0, lines.size() - height);
        int start = Math.min(Math.max(0, offset), maxOffset);
        List<String> visible = new ArrayList<>(
                lines.subList(start, Math.min(lines.size(), start + height)));
        while (visible.size() < height) {
            visible.add("");
        }
        return visible;
    }

    private static int windowStart(int size, int selected, int visibleRows) {
        if (visibleRows <= 0 || size <= visibleRows) {
            return 0;
        }
        int half = visibleRows / 2;
        return Math.max(0, Math.min(selected - half, size - visibleRows));
    }

    private static List<String> wrapAll(String text, int width) {
        List<String> result = new ArrayList<>();
        for (String line : text.split("\\R", -1)) {
            result.addAll(wrapLine(line, width));
        }
        return result;
    }

    private static List<String> wrapLine(String line, int width) {
        if (width <= 0) {
            return List.of("");
        }
        String normalized = line.replace("\t", "    ");
        if (normalized.length() <= width) {
            return List.of(normalized);
        }

        int indentLength = 0;
        while (indentLength < normalized.length() && normalized.charAt(indentLength) == ' ') {
            indentLength++;
        }
        String indent = normalized.substring(0, indentLength);
        String body = normalized.substring(indentLength);
        List<String> result = new ArrayList<>();
        String prefix = indent;

        while (prefix.length() + body.length() > width) {
            int available = Math.max(1, width - prefix.length());
            int breakAt = body.lastIndexOf(' ', available);
            if (breakAt <= 0) {
                breakAt = available;
            }
            result.add((prefix + body.substring(0, breakAt)).stripTrailing());
            body = body.substring(breakAt).stripLeading();
            prefix = indent + "  ";
            if (prefix.length() >= width) {
                prefix = "";
            }
        }
        result.add(prefix + body);
        return result;
    }

    private String headerLine(String content, int innerWidth, Function<String, String> styler) {
        String plain = truncate(content, innerWidth);
        int padding = Math.max(0, innerWidth - TextWidth.visibleLength(plain));
        return style.dim("│") + styler.apply(plain) + " ".repeat(padding) + style.dim("│");
    }

    private String twoPaneHeader(String left, String right, int leftWidth, int rightWidth) {
        return style.dim("│")
                + style.bold(TextWidth.padRight(left, leftWidth))
                + style.dim("│")
                + style.bold(TextWidth.padRight(right, rightWidth))
                + style.dim("│");
    }

    private static String border(char left, char fill, char right, int width) {
        return left + String.valueOf(fill).repeat(width - 2) + right;
    }

    private static String separator(int width) {
        return "├" + "─".repeat(width - 2) + "┤";
    }

    private static String truncate(String text, int width) {
        if (width <= 0) {
            return "";
        }
        if (text.length() <= width) {
            return text;
        }
        if (width == 1) {
            return "…";
        }
        return text.substring(0, width - 1) + "…";
    }

    private static String statusText(TuiModel model) {
        if (model.isSearching()) {
            return "Search: " + model.searchQuery() + "_   (Enter apply, Esc cancel)";
        }
        if (model.helpVisible()) {
            return "Help visible - press h or Esc to close";
        }
        if (!model.statusMessage().isBlank()) {
            return model.statusMessage();
        }
        if (model.hasSearchQuery()) {
            return "Filter: " + model.searchQuery() + "   (Esc clears)";
        }
        return "";
    }

    private static String footerText() {
        return "↑/↓ move  →/Enter open  ← back  / search  r run  PgUp/PgDn scroll  h help  q quit";
    }

    private static String helpText() {
        return String.join("\n",
                "SmartCity Command Center - keys",
                "",
                "  ↑/↓ or k/j      move selection",
                "  →/Enter or l    open a command group",
                "  ←/Backspace     go to the previous level",
                "  /               search commands",
                "  Enter           apply the search",
                "  Esc             clear search or close help",
                "  r               run the selected command when it has no required arguments",
                "  PgUp/PgDn       scroll the details pane",
                "  h               toggle this help",
                "  q               quit",
                "",
                "Direct commands remain available in the shell:",
                "  smartcity <group> <command> --help");
    }
}
