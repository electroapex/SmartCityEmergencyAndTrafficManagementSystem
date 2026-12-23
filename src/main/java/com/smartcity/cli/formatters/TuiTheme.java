package com.smartcity.cli.formatters;

import picocli.CommandLine.Help;

/**
 * Premium multi-color theme for the SmartCity Command Center console.
 *
 * <p>Central palette used by every screen. Screens must use these roles rather
 * than emitting ANSI codes directly. Colors are restored to the base canvas
 * after each styled segment so nested cells keep their correct background.</p>
 */
public final class TuiTheme {

    public static final String CANVAS = "#0B1220";
    public static final String PANEL = "#111C2E";
    public static final String PANEL_ALT = "#162438";
    public static final String HEADER = "#14243D";
    public static final String FOOTER = "#101A2B";
    public static final String BORDER = "#2A405C";
    public static final String BORDER_BRIGHT = "#4E82B8";
    public static final String TEXT = "#EAF2FF";
    public static final String TEXT_SECONDARY = "#9FB3CC";
    public static final String TEXT_MUTED = "#6C86A4";

    public static final String ACCENT = "#38BDF8";
    public static final String SELECTED_BG = "#1B3A5C";
    public static final String HIGHLIGHT_BG = "#244E78";
    public static final String SUCCESS = "#34D399";
    public static final String WARNING = "#FBBF24";
    public static final String ERROR = "#FB7185";
    public static final String INFO = "#60A5FA";
    public static final String CRITICAL = "#F43F5E";
    public static final String VIOLET = "#A78BFA";
    public static final String TEAL = "#2DD4BF";
    public static final String AMBER = "#F59E0B";

    private static final String BOLD = "\u001B[1m";
    private static final String RESET_BOLD = "\u001B[22m";
    private static final String RESET_FOREGROUND = "\u001B[39m";

    private final boolean enabled;
    private final Background background;

    public TuiTheme(boolean enabled) {
        this.enabled = enabled;
        this.background = enabled ? Background.truecolor(CANVAS) : Background.none();
    }

    public boolean enabled() {
        return enabled;
    }

    public String enter() {
        return background.on();
    }

    public String exit() {
        return enabled ? "\u001B[0m" : "";
    }

    public String bold(String text) {
        return wrapBold(text, TEXT);
    }

    public String dim(String text) {
        return foreground(text, TEXT_MUTED);
    }

    public String text(String text) {
        return foreground(text, TEXT);
    }

    public String secondary(String text) {
        return foreground(text, TEXT_SECONDARY);
    }

    public String red(String text) {
        return foreground(text, ERROR);
    }

    public String yellow(String text) {
        return foreground(text, WARNING);
    }

    public String green(String text) {
        return foreground(text, SUCCESS);
    }

    public String cyan(String text) {
        return foreground(text, INFO);
    }

    public String accent(String text) {
        return foreground(text, ACCENT);
    }

    public String violet(String text) {
        return foreground(text, VIOLET);
    }

    public String teal(String text) {
        return foreground(text, TEAL);
    }

    public String amber(String text) {
        return foreground(text, AMBER);
    }

    public String critical(String text) {
        return foreground(text, CRITICAL);
    }

    public String border(String text) {
        return foreground(text, BORDER);
    }

    public String strongBorder(String text) {
        return foreground(text, BORDER_BRIGHT);
    }

    public String header(String text) {
        return segment(text, TEXT, HEADER, false);
    }

    public String headerSecondary(String text) {
        return segment(text, TEXT_SECONDARY, HEADER, false);
    }

    public String footer(String text) {
        return segment(text, TEXT_MUTED, FOOTER, false);
    }

    public String footerSecondary(String text) {
        return segment(text, TEXT_SECONDARY, FOOTER, false);
    }

    public String surface(String text) {
        return segment(text, TEXT, PANEL, false);
    }

    public String surfaceAlt(String text) {
        return segment(text, TEXT, PANEL_ALT, false);
    }

    public String selected(String text) {
        return segment(text, ACCENT, SELECTED_BG, true);
    }

    public String highlight(String text) {
        return segment(text, TEXT, HIGHLIGHT_BG, false);
    }

    public String successBadge(String text) {
        return segment(text, SUCCESS, PANEL_ALT, true);
    }

    public String warningBadge(String text) {
        return segment(text, WARNING, PANEL_ALT, true);
    }

    public String errorBadge(String text) {
        return segment(text, ERROR, PANEL_ALT, true);
    }

    public String infoBadge(String text) {
        return segment(text, INFO, PANEL_ALT, true);
    }

    /**
     * Picocli help palette built from the same theme.
     */
    public static Help.ColorScheme helpColorScheme(boolean enabled) {
        if (!enabled) {
            return Help.defaultColorScheme(Help.Ansi.OFF);
        }
        return new Help.ColorScheme.Builder(Help.Ansi.ON)
                .commands(helpStyle(ACCENT))
                .options(helpStyle(INFO))
                .parameters(helpStyle(WARNING))
                .optionParams(helpStyle(TEXT_SECONDARY))
                .errors(helpStyle(ERROR))
                .build();
    }

    private static Help.Ansi.IStyle helpStyle(String hex) {
        Background foreground = Background.truecolor(hex);
        return new Help.Ansi.IStyle() {
            @Override
            public String on() {
                return foreground.on();
            }

            @Override
            public String off() {
                return RESET_FOREGROUND;
            }
        };
    }

    private String wrapBold(String text, String hex) {
        if (!enabled) {
            return text;
        }
        return BOLD + Background.truecolor(hex).on() + text + RESET_BOLD + RESET_FOREGROUND;
    }

    private String foreground(String text, String hex) {
        if (!enabled) {
            return text;
        }
        return Background.truecolor(hex).on() + text + RESET_FOREGROUND;
    }

    private String segment(String text, String foregroundHex, String backgroundHex, boolean bold) {
        if (!enabled) {
            return text;
        }
        StringBuilder result = new StringBuilder();
        if (bold) {
            result.append(BOLD);
        }
        result.append(Background.truecolor(foregroundHex).on());
        result.append(Background.truecolor(backgroundHex).on());
        result.append(text);
        result.append(background.on());
        result.append(RESET_FOREGROUND);
        if (bold) {
            result.append(RESET_BOLD);
        }
        return result.toString();
    }

    /** ANSI SGR foreground/background builder for hex colors. */
    private record Background(String on) {

        static Background none() {
            return new Background("");
        }

        static Background truecolor(String hex) {
            return new Background("\u001B[38;2;" + rgb(hex) + "m");
        }

        private static String rgb(String hex) {
            String value = hex != null && hex.startsWith("#") ? hex.substring(1) : hex;
            if (value == null || value.length() != 6) {
                throw new IllegalArgumentException("Expected a 6-digit hex color: " + hex);
            }
            int red = Integer.parseInt(value.substring(0, 2), 16);
            int green = Integer.parseInt(value.substring(2, 4), 16);
            int blue = Integer.parseInt(value.substring(4, 6), 16);
            return red + ";" + green + ";" + blue;
        }
    }
}
