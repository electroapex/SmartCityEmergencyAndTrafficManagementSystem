package com.smartcity.cli.commands.interactive;

import com.smartcity.cli.formatters.TuiTheme;
import com.smartcity.common.utilities.AppVersion;
import com.smartcity.common.utilities.TextWidth;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.stream.Collectors;

/**
 * Premium application frame: gradient-banded header, breadcrumb, body,
 * color-coded status bar and key-hint footer.
 */
public final class TuiFrameRenderer {

    private static final String NEW_LINE = System.lineSeparator();
    private static final int MIN_WIDTH = 80;
    private static final int MIN_HEIGHT = 20;

    private final TuiTheme theme;

    public TuiFrameRenderer(TuiTheme theme) {
        this.theme = Objects.requireNonNull(theme, "theme");
    }

    public String render(List<TuiScreen> stack, int width, int height) {
        if (stack == null || stack.isEmpty()) {
            throw new IllegalArgumentException("stack must not be empty");
        }
        TuiScreen current = stack.get(stack.size() - 1);

        if (width < MIN_WIDTH || height < MIN_HEIGHT) {
            return "Terminal too small: " + width + "x" + height
                    + ". Need at least " + MIN_WIDTH + "x" + MIN_HEIGHT + "." + NEW_LINE;
        }

        int innerWidth = width - 2;
        int bodyHeight = height - 8;
        List<String> body = current.body(innerWidth, bodyHeight);
        String breadcrumb = stack.stream()
                .map(TuiScreen::title)
                .collect(Collectors.joining("  ›  "));

        List<String> lines = new ArrayList<>();
        lines.add(theme.border("╭" + "─".repeat(innerWidth) + "╮"));
        lines.add(barLine(
                "◆  " + AppVersion.APPLICATION_NAME + "   " + AppVersion.version(),
                innerWidth, theme.accent(""), true));
        lines.add(barLine("   " + breadcrumb, innerWidth, theme.violet(""), true));
        lines.add(theme.border("├" + "─".repeat(innerWidth) + "┤"));
        for (int row = 0; row < bodyHeight; row++) {
            lines.add(boxLine(row < body.size() ? body.get(row) : "", innerWidth));
        }
        lines.add(theme.border("├" + "─".repeat(innerWidth) + "┤"));
        lines.add(barLine(current.statusMessage(), innerWidth, theme.green(""), false));
        lines.add(barLine(current.footerHints(), innerWidth, theme.teal(""), false));
        lines.add(theme.border("╰" + "─".repeat(innerWidth) + "╯"));
        return String.join(NEW_LINE, lines) + NEW_LINE;
    }

    private String boxLine(String content, int innerWidth) {
        String truncated = TextWidth.truncate(content, innerWidth);
        int padding = Math.max(0, innerWidth - TextWidth.visibleLength(truncated));
        return theme.border("│") + truncated + " ".repeat(padding) + theme.border("│");
    }

    private String barLine(String content, int innerWidth, String accent, boolean header) {
        String plain = TextWidth.truncate(content == null ? "" : content, innerWidth);
        int padding = Math.max(0, innerWidth - TextWidth.visibleLength(plain));
        String full = "│" + plain + " ".repeat(padding) + "│";
        return header ? theme.header(full) : theme.footer(full);
    }
}
