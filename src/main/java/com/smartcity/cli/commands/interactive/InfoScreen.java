package com.smartcity.cli.commands.interactive;

import com.smartcity.cli.interactive.KeyStroke;
import com.smartcity.cli.interactive.TerminalKey;
import com.smartcity.cli.formatters.TuiTheme;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.function.Supplier;

/**
 * Scrollable read-only content, used for settings summaries and modules whose
 * business operations belong to a later phase.
 */
public final class InfoScreen implements TuiScreen {

    private final String title;
    private final Supplier<List<String>> content;
    private final Supplier<ScreenResult> backAction;
    private final TuiTheme theme;

    private int scrollOffset;

    public InfoScreen(
            String title,
            Supplier<List<String>> content,
            Supplier<ScreenResult> backAction,
            TuiTheme theme) {
        this.title = Objects.requireNonNull(title, "title");
        this.content = Objects.requireNonNull(content, "content");
        this.backAction = Objects.requireNonNull(backAction, "backAction");
        this.theme = Objects.requireNonNull(theme, "theme");
    }

    @Override
    public String title() {
        return title;
    }

    @Override
    public List<String> body(int width, int height) {
        List<String> wrapped = TuiText.wrapAll(content.get(), width);
        if (wrapped.isEmpty() || height <= 0) {
            return List.of();
        }
        int maximum = Math.max(0, wrapped.size() - height);
        scrollOffset = Math.max(0, Math.min(scrollOffset, maximum));
        List<String> visible = new ArrayList<>(
                wrapped.subList(scrollOffset, Math.min(wrapped.size(), scrollOffset + height)));
        while (visible.size() < height) {
            visible.add("");
        }
        if (maximum > 0) {
            visible.set(visible.size() - 1, theme.dim(
                    "  … " + (scrollOffset + 1) + "-" + Math.min(wrapped.size(), scrollOffset + height)
                            + " of " + wrapped.size() + " lines"));
        }
        return visible;
    }

    @Override
    public ScreenResult handle(KeyStroke key) {
        int page = 8;
        switch (key.key()) {
            case UP -> scrollOffset = Math.max(0, scrollOffset - 1);
            case DOWN -> scrollOffset += 1;
            case PAGE_UP -> scrollOffset = Math.max(0, scrollOffset - page);
            case PAGE_DOWN -> scrollOffset += page;
            case HOME -> scrollOffset = 0;
            case LEFT, ESCAPE -> {
                return backAction.get();
            }
            case CHARACTER -> {
                char character = Character.toLowerCase(key.character());
                if (character == 'q') {
                    return backAction.get();
                }
                if (character == 'k') {
                    scrollOffset = Math.max(0, scrollOffset - 1);
                } else if (character == 'j') {
                    scrollOffset += 1;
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
        return "↑/↓ scroll  PgUp/PgDn page  ←/Esc back";
    }
}
