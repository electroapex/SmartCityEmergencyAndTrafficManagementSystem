package com.smartcity.cli.commands.interactive;

import com.smartcity.cli.formatters.TuiTheme;
import com.smartcity.cli.interactive.KeyStroke;
import com.smartcity.cli.interactive.TerminalKey;
import com.smartcity.common.utilities.TextWidth;
import com.smartcity.services.DashboardService;

import java.util.ArrayList;
import java.util.List;

/**
 * Premium main dashboard: live KPI cards, recent activity, and a color-coded
 * module navigator with descriptions.
 */
public final class DashboardScreen implements TuiScreen {

    private final TuiContext context;
    private final List<MenuItem> items;
    private final TuiTheme theme;
    private final TuiPanel panel;

    private int selected;
    private int scrollOffset;

    public DashboardScreen(TuiContext context) {
        this.context = context;
        this.items = ModuleCatalog.items(context);
        this.theme = ScreenSupport.style(context);
        this.panel = new TuiPanel(theme);
    }

    @Override
    public String title() {
        return "Dashboard";
    }

    @Override
    public List<String> body(int width, int height) {
        int leftWidth = Math.max(38, (int) Math.round((width - 3) * 0.43));
        int rightWidth = width - 3 - leftWidth;
        List<String> left = overviewLines(height, leftWidth);
        List<String> right = moduleLines(height, rightWidth);

        List<String> lines = new ArrayList<>();
        for (int row = 0; row < height; row++) {
            String leftCell = row < left.size() ? TextWidth.truncate(left.get(row), leftWidth) : "";
            String rightCell = row < right.size() ? TextWidth.truncate(right.get(row), rightWidth) : "";
            lines.add(theme.border("│")
                    + TextWidth.padRight(leftCell, leftWidth)
                    + theme.border("│")
                    + TextWidth.padRight(rightCell, rightWidth)
                    + theme.border("│"));
        }
        return lines;
    }

    private List<String> overviewLines(int height, int width) {
        DashboardService.DashboardSnapshot snapshot = context.dashboard().snapshot();
        List<String> lines = new ArrayList<>();
        lines.add(theme.accent("◆  OPERATIONS OVERVIEW"));
        lines.add("");
        lines.add(kpi("Emergency Calls", Integer.toString(snapshot.emergencyCalls()), theme.critical("●"), theme));
        lines.add(kpi("Active Emergencies", Long.toString(snapshot.activeEmergencies()), theme.amber("●"), theme));
        lines.add(kpi("Hospitals", Integer.toString(snapshot.hospitals()), theme.teal("●"), theme));
        lines.add(kpi("Available Beds", snapshot.availableBeds() + "/" + snapshot.totalBeds(), theme.green("●"), theme));
        lines.add(kpi("Registered Patients", Integer.toString(snapshot.patients()), theme.violet("●"), theme));
        lines.add(kpi("Road Segments", Integer.toString(snapshot.roads()), theme.cyan("●"), theme));
        lines.add(kpi("Active Closures", Long.toString(snapshot.roadClosures()), theme.red("●"), theme));
        lines.add(kpi("Traffic Signals", Integer.toString(snapshot.trafficSignals()), theme.yellow("●"), theme));
        lines.add("");
        lines.add(theme.violet("◆  RECENT EMERGENCY ACTIVITY"));
        int slots = Math.max(0, height - lines.size());
        for (int index = 0; index < slots && index < snapshot.recentActivity().size(); index++) {
            lines.add(theme.secondary(TextWidth.truncate(
                    "  " + snapshot.recentActivity().get(index), width)));
        }
        return lines;
    }

    private static String kpi(String key, String value, String marker, TuiTheme theme) {
        return "  " + marker + " " + TextWidth.padRight(key, 22) + theme.bold(value);
    }

    private List<String> moduleLines(int height, int width) {
        List<String> lines = new ArrayList<>();
        lines.add(theme.accent("◆  COMMAND MODULES"));
        lines.add(theme.secondary("   Select a module to open its dedicated screen"));
        lines.add("");

        int available = Math.max(1, height - lines.size() - 1);
        int rows = Math.min(items.size(), available);
        boolean showCounter = items.size() > rows && available > 1;
        if (showCounter) {
            rows = available - 1;
        }
        if (selected < scrollOffset) {
            scrollOffset = selected;
        } else if (selected >= scrollOffset + rows) {
            scrollOffset = selected - rows + 1;
        }
        int maximum = Math.max(0, items.size() - rows);
        scrollOffset = Math.max(0, Math.min(scrollOffset, maximum));

        for (int row = 0; row < rows; row++) {
            int index = scrollOffset + row;
            if (index >= items.size()) {
                break;
            }
            MenuItem item = items.get(index);
            boolean isSelected = index == selected;
            String marker = isSelected ? "▸ " : "  ";
            String badge = moduleBadge(index);
            String labelText = marker + badge + "  " + item.label();
            String label = isSelected
                    ? theme.selected(TextWidth.truncate(labelText, width))
                    : TextWidth.truncate(labelText, width);
            lines.add(label);
            if (isSelected && height - lines.size() > 1) {
                lines.add(theme.infoBadge("   " + TextWidth.truncate(item.description(), width - 6)));
            }
        }
        if (showCounter) {
            lines.add(theme.dim("  ── " + (scrollOffset + 1) + "–"
                    + (scrollOffset + rows) + " of " + items.size() + " ──"));
        }
        return lines;
    }

    private String moduleBadge(int index) {
        return switch (index) {
            case 0 -> theme.critical("[EMR]");
            case 1 -> theme.teal("[HOS]");
            case 2 -> theme.cyan("[ROA]");
            case 3 -> theme.violet("[RTE]");
            case 4 -> theme.amber("[COM]");
            case 5 -> theme.yellow("[TRF]");
            case 6 -> theme.green("[LRU]");
            case 7 -> theme.accent("[ALG]");
            case 8 -> theme.secondary("[BNC]");
            case 9 -> theme.infoBadge("[DAT]");
            case 10 -> theme.successBadge("[SYS]");
            default -> theme.errorBadge("[EXT]");
        };
    }

    @Override
    public ScreenResult handle(KeyStroke key) {
        switch (key.key()) {
            case UP -> selected = Math.floorMod(selected - 1, items.size());
            case DOWN -> selected = Math.floorMod(selected + 1, items.size());
            case PAGE_UP -> selected = Math.max(0, selected - 8);
            case PAGE_DOWN -> selected = Math.min(items.size() - 1, selected + 8);
            case HOME -> selected = 0;
            case END -> selected = items.size() - 1;
            case ENTER, RIGHT -> {
                return items.get(selected).action().get();
            }
            case LEFT, ESCAPE -> {
                return ScreenResult.none();
            }
            case CHARACTER -> {
                char character = Character.toLowerCase(key.character());
                if (character == 'q') {
                    return ScreenResult.exit();
                }
                if (character == 'h') {
                    return ScreenResult.push(helpScreen());
                }
                if (character == 'j') {
                    selected = Math.floorMod(selected + 1, items.size());
                } else if (character == 'k') {
                    selected = Math.floorMod(selected - 1, items.size());
                }
            }
            default -> {
                // Ignore other keys.
            }
        }
        return ScreenResult.none();
    }

    private TuiScreen helpScreen() {
        return new InfoScreen("Keyboard Help", () -> List.of(
                "Dashboard and menus",
                "  ↑/↓ or k/j      move the selection",
                "  →/Enter or l    open the selected screen",
                "  ←/Esc            return to the previous screen",
                "  PgUp/PgDn        jump through long menus or tables",
                "  Home/End         first/last item or page",
                "  h                show this help",
                "  q                leave the current menu",
                "",
                "Forms",
                "  Tab/Shift+Tab    move between fields",
                "  ↑/↓              move between fields",
                "  ←/→              edit a choice or move the text cursor",
                "  Enter            next field, or submit on the button",
                "  Esc              cancel the form",
                "",
                "In the dashboard, 'q' exits the application.",
                "In other screens, 'q' behaves like back."), ScreenResult::pop, theme);
    }

    @Override
    public String footerHints() {
        return "↑/↓ move   →/Enter open   PgUp/PgDn page   h help   q quit";
    }

    @Override
    public String statusMessage() {
        return items.get(Math.min(selected, items.size() - 1)).description();
    }
}
