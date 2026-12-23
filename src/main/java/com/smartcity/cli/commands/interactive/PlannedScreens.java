package com.smartcity.cli.commands.interactive;

import com.smartcity.cli.formatters.TuiTheme;

import java.util.ArrayList;
import java.util.List;

/**
 * Consistent screen for modules whose business logic belongs to a later phase.
 */
public final class PlannedScreens {

    private PlannedScreens() {
    }

    public static TuiScreen info(
            String title,
            String summary,
            List<String> plannedOperations,
            String cliHint,
            TuiTheme style) {
        return new InfoScreen(title, () -> {
            List<String> lines = new ArrayList<>();
            lines.add(summary);
            lines.add("");
            lines.add("Status: not available in the current development phase.");
            lines.add("");
            lines.add("Planned operations:");
            for (String operation : plannedOperations) {
                lines.add("  - " + operation);
            }
            lines.add("");
            lines.add("Planned CLI interface: " + cliHint);
            lines.add("Use 'smartcity " + cliHint + " --help' for the current command surface.");
            lines.add("");
            lines.add("The screen architecture is ready; business logic and algorithms arrive in later phases.");
            return lines;
        }, ScreenResult::pop, style);
    }
}
