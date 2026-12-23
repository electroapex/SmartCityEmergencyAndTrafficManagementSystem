package com.smartcity.cli.commands.interactive;

import com.smartcity.cli.formatters.TuiTheme;

import java.util.ArrayList;
import java.util.List;

/**
 * Reusable rounded panels for the premium console layout.
 */
public final class TuiPanel {

    private final TuiTheme theme;

    public TuiPanel(TuiTheme theme) {
        this.theme = theme;
    }

    /**
     * Renders a titled panel with an accent-colored header and bordered body.
     */
    public List<String> box(String title, List<String> body, int width, TuiTheme accent) {
        if (width < 12) {
            return new ArrayList<>(body);
        }
        int inner = width - 2;
        List<String> lines = new ArrayList<>();
        lines.add(theme.border("╭" + "─".repeat(inner) + "╮"));
        lines.add(borderLine(
                " " + theme.bold(title) + " ".repeat(Math.max(0, inner - title.length() - 2)),
                accent));
        lines.add(theme.border("├" + "─".repeat(inner) + "┤"));
        for (String row : body) {
            String plain = theme.enabled()
                    ? com.smartcity.common.utilities.TextWidth.truncate(row, inner)
                    : com.smartcity.common.utilities.TextWidth.truncate(row, inner);
            int padding = Math.max(0, inner
                    - com.smartcity.common.utilities.TextWidth.visibleLength(plain));
            lines.add(theme.border("│") + plain + " ".repeat(padding) + theme.border("│"));
        }
        lines.add(theme.border("╰" + "─".repeat(inner) + "╯"));
        return lines;
    }

    private String borderLine(String content, TuiTheme accent) {
        String left = theme.border("│");
        String center = accent != null ? accent.strongBorder(content) : theme.strongBorder(content);
        return left + center + theme.border("│");
    }

    public static String sectionLabel(TuiTheme theme, String label, String description, int width) {
        String title = theme.bold(label);
        if (description == null || description.isBlank()) {
            return title;
        }
        return title + "  " + theme.secondary(description);
    }
}
