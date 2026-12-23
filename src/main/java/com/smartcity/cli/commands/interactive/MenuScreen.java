package com.smartcity.cli.commands.interactive;

import com.smartcity.cli.formatters.TuiTheme;
import com.smartcity.cli.interactive.KeyStroke;
import com.smartcity.cli.interactive.TerminalKey;
import com.smartcity.common.utilities.TextWidth;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.function.Supplier;

/**
 * Vertical option menu with badges, descriptions, color-coded categories and
 * a live scroll window.
 */
public final class MenuScreen implements TuiScreen {

    public interface BadgeProvider {
        String badge(MenuItem item, int index);
    }

    private final String title;
    private final Supplier<List<String>> header;
    private final List<MenuItem> items;
    private final BadgeProvider badgeProvider;
    private final Supplier<ScreenResult> backAction;
    private final TuiTheme theme;
    private final TuiPanel panel;

    private int selected;
    private int scrollOffset;
    private int lastVisibleRows = 6;

    public MenuScreen(
            String title,
            Supplier<List<String>> header,
            List<MenuItem> items,
            Supplier<ScreenResult> backAction,
            TuiTheme theme) {
        this(title, header, items, null, backAction, theme);
    }

    public MenuScreen(
            String title,
            List<MenuItem> items,
            Supplier<ScreenResult> backAction,
            TuiTheme theme) {
        this(title, List::of, items, null, backAction, theme);
    }

    public MenuScreen(
            String title,
            Supplier<List<String>> header,
            List<MenuItem> items,
            BadgeProvider badgeProvider,
            Supplier<ScreenResult> backAction,
            TuiTheme theme) {
        this.title = Objects.requireNonNull(title, "title");
        this.header = Objects.requireNonNull(header, "header");
        this.items = List.copyOf(Objects.requireNonNull(items, "items"));
        this.badgeProvider = badgeProvider;
        this.backAction = Objects.requireNonNull(backAction, "backAction");
        this.theme = Objects.requireNonNull(theme, "theme");
        this.panel = new TuiPanel(theme);
    }

    @Override
    public String title() {
        return title;
    }

    @Override
    public List<String> body(int width, int height) {
        List<String> lines = new ArrayList<>();
        for (String headerLine : header.get()) {
            lines.add(TextWidth.truncate(headerLine, width));
        }
        if (items.isEmpty()) {
            lines.add("  No options available.");
            return lines;
        }

        int availableRows = Math.max(1, height - lines.size());
        int rows = Math.min(items.size(), availableRows);
        boolean showCounter = items.size() > rows && availableRows > 1;
        if (showCounter) {
            rows = availableRows - 1;
        }
        lastVisibleRows = rows;
        adjustScroll(rows);

        for (int row = 0; row < rows; row++) {
            int index = scrollOffset + row;
            if (index >= items.size()) {
                break;
            }
            lines.add(renderItem(items.get(index), index, index == selected, width));
        }
        if (showCounter) {
            lines.add(theme.dim("  ── " + (scrollOffset + 1) + "–"
                    + (scrollOffset + rows) + " of " + items.size() + " ──"));
        }
        return lines;
    }

    private String renderItem(MenuItem item, int index, boolean isSelected, int width) {
        String badge = badgeProvider == null
                ? categoryBadge(index)
                : badgeProvider.badge(item, index);
        String marker = isSelected ? "▸ " : "  ";
        String label = marker + badge + "  " + item.label();
        String description = item.description();

        int remaining = width - TextWidth.visibleLength(label) - 3;
        String visibleDescription = description.isEmpty() || remaining <= 4
                ? ""
                : TextWidth.truncate(description, remaining);

        if (isSelected) {
            String plain = visibleDescription.isEmpty()
                    ? label
                    : label + "  │  " + visibleDescription;
            return theme.selected(TextWidth.padRight(plain, width));
        }
        return visibleDescription.isEmpty()
                ? TextWidth.truncate(label, width)
                : label + "  │  " + theme.secondary(visibleDescription);
    }

    private String categoryBadge(int index) {
        return switch (index % 4) {
            case 0 -> theme.infoBadge("01");
            case 1 -> theme.successBadge("02");
            case 2 -> theme.warningBadge("03");
            default -> theme.violet("◆");
        };
    }

    private void adjustScroll(int rows) {
        if (selected < scrollOffset) {
            scrollOffset = selected;
        } else if (selected >= scrollOffset + rows) {
            scrollOffset = selected - rows + 1;
        }
        int maximum = Math.max(0, items.size() - rows);
        scrollOffset = Math.max(0, Math.min(scrollOffset, maximum));
    }

    @Override
    public ScreenResult handle(KeyStroke key) {
        if (items.isEmpty()) {
            return key.key() == TerminalKey.LEFT || key.key() == TerminalKey.ESCAPE
                    ? backAction.get()
                    : ScreenResult.none();
        }

        switch (key.key()) {
            case UP -> selected = Math.floorMod(selected - 1, items.size());
            case DOWN -> selected = Math.floorMod(selected + 1, items.size());
            case PAGE_UP -> selected = Math.max(0, selected - lastVisibleRows);
            case PAGE_DOWN -> selected = Math.min(items.size() - 1, selected + lastVisibleRows);
            case HOME -> selected = 0;
            case END -> selected = items.size() - 1;
            case ENTER, RIGHT -> {
                return items.get(selected).action().get();
            }
            case LEFT, ESCAPE -> {
                return backAction.get();
            }
            case CHARACTER -> {
                char character = Character.toLowerCase(key.character());
                if (character == 'q') {
                    return backAction.get();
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

    @Override
    public String footerHints() {
        return "↑/↓ move   →/Enter select   ←/Esc back   PgUp/PgDn page   q quit";
    }

    @Override
    public String statusMessage() {
        if (items.isEmpty()) {
            return "";
        }
        MenuItem item = items.get(Math.min(selected, items.size() - 1));
        return "▸ " + item.label() + "  —  " + item.description();
    }
}
