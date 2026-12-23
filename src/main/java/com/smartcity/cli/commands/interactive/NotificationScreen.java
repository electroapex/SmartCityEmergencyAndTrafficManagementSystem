package com.smartcity.cli.commands.interactive;

import com.smartcity.cli.interactive.KeyStroke;
import com.smartcity.cli.formatters.TuiTheme;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.function.Supplier;

/**
 * Success/warning/error/info screen shown after an operation.
 */
public final class NotificationScreen implements TuiScreen {

    public enum Kind {
        SUCCESS,
        WARNING,
        ERROR,
        INFO
    }

    private final String title;
    private final Kind kind;
    private final String message;
    private final List<String> details;
    private final Supplier<ScreenResult> onDismiss;
    private final TuiTheme theme;

    public NotificationScreen(
            String title,
            Kind kind,
            String message,
            List<String> details,
            Supplier<ScreenResult> onDismiss,
            TuiTheme theme) {
        this.title = Objects.requireNonNull(title, "title");
        this.kind = Objects.requireNonNull(kind, "kind");
        this.message = Objects.requireNonNull(message, "message");
        this.details = List.copyOf(Objects.requireNonNull(details, "details"));
        this.onDismiss = Objects.requireNonNull(onDismiss, "onDismiss");
        this.theme = Objects.requireNonNull(theme, "theme");
    }

    @Override
    public String title() {
        return title;
    }

    @Override
    public List<String> body(int width, int height) {
        List<String> lines = new ArrayList<>();
        lines.add(renderKind());
        lines.add("");
        lines.addAll(TuiText.wrap(message, width));
        if (!details.isEmpty()) {
            lines.add("");
            lines.addAll(TuiText.wrapAll(details, width));
        }
        lines.add("");
        lines.add("Press Enter to continue.");
        return lines;
    }

    private String renderKind() {
        return switch (kind) {
            case SUCCESS -> theme.successBadge("  ✓  SUCCESS  ");
            case WARNING -> theme.warningBadge("  !  WARNING  ");
            case ERROR -> theme.errorBadge("  ✖  ERROR  ");
            case INFO -> theme.infoBadge("  i  INFO  ");
        };
    }

    @Override
    public ScreenResult handle(KeyStroke key) {
        return switch (key.key()) {
            case ENTER, ESCAPE, LEFT, RIGHT -> onDismiss.get();
            case CHARACTER -> {
                char character = Character.toLowerCase(key.character());
                yield character == 'q' || character == ' ' ? onDismiss.get() : ScreenResult.none();
            }
            default -> ScreenResult.none();
        };
    }

    @Override
    public String footerHints() {
        return "Enter/Esc continue";
    }
}
