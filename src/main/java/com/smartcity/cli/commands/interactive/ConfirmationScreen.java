package com.smartcity.cli.commands.interactive;

import com.smartcity.cli.interactive.KeyStroke;
import com.smartcity.cli.interactive.TerminalKey;
import com.smartcity.cli.formatters.TuiTheme;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.function.Supplier;

/**
 * Modal yes/no decision rendered inside the main frame.
 */
public final class ConfirmationScreen implements TuiScreen {

    private final String title;
    private final List<String> message;
    private final String yesLabel;
    private final String noLabel;
    private final Supplier<ScreenResult> onYes;
    private final Supplier<ScreenResult> onNo;
    private final TuiTheme theme;

    private boolean yesSelected;

    public ConfirmationScreen(
            String title,
            List<String> message,
            String yesLabel,
            String noLabel,
            boolean defaultYes,
            Supplier<ScreenResult> onYes,
            Supplier<ScreenResult> onNo,
            TuiTheme theme) {
        this.title = Objects.requireNonNull(title, "title");
        this.message = List.copyOf(Objects.requireNonNull(message, "message"));
        this.yesLabel = Objects.requireNonNull(yesLabel, "yesLabel");
        this.noLabel = Objects.requireNonNull(noLabel, "noLabel");
        this.yesSelected = defaultYes;
        this.onYes = Objects.requireNonNull(onYes, "onYes");
        this.onNo = Objects.requireNonNull(onNo, "onNo");
        this.theme = Objects.requireNonNull(theme, "theme");
    }

    @Override
    public String title() {
        return title;
    }

    @Override
    public List<String> body(int width, int height) {
        List<String> lines = new ArrayList<>(TuiText.wrapAll(message, width));
        lines.add("");
        lines.add(renderButton(noLabel, !yesSelected) + "    " + renderButton(yesLabel, yesSelected));
        return lines;
    }

    private String renderButton(String label, boolean selected) {
        String button = "[ " + label + " ]";
        return selected ? theme.warningBadge(button) : theme.dim(button);
    }

    @Override
    public ScreenResult handle(KeyStroke key) {
        switch (key.key()) {
            case LEFT, RIGHT, UP, DOWN, TAB -> yesSelected = !yesSelected;
            case ENTER -> {
                return yesSelected ? onYes.get() : onNo.get();
            }
            case ESCAPE -> {
                return onNo.get();
            }
            case CHARACTER -> {
                char character = Character.toLowerCase(key.character());
                if (character == 'y') {
                    return onYes.get();
                }
                if (character == 'n' || character == 'q') {
                    return onNo.get();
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
        return "←/→ choose  Enter confirm  Esc cancel  y yes  n no";
    }
}
