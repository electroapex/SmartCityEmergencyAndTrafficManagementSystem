package com.smartcity.cli.commands.interactive;

import com.smartcity.cli.formatters.TuiTheme;

import java.util.List;

/**
 * Shared constructors for screen feedback.
 */
public final class ScreenSupport {

    private ScreenSupport() {
    }

    public static TuiTheme style(TuiContext context) {
        return new TuiTheme(context.output().colorEnabled());
    }

    public static NotificationScreen success(
            TuiTheme style, String title, String message, List<String> details) {
        return new NotificationScreen(
                title, NotificationScreen.Kind.SUCCESS, message, details,
                ScreenResult::pop, style);
    }

    public static NotificationScreen warning(
            TuiTheme style, String title, String message, List<String> details) {
        return new NotificationScreen(
                title, NotificationScreen.Kind.WARNING, message, details,
                ScreenResult::pop, style);
    }

    public static NotificationScreen error(
            TuiTheme style, String title, String message, List<String> details) {
        return new NotificationScreen(
                title, NotificationScreen.Kind.ERROR, message, details,
                ScreenResult::pop, style);
    }
}
