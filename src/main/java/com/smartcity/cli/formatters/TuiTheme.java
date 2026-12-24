package com.smartcity.cli.formatters;

import picocli.CommandLine.Help;

/**
 * Blue-free, high-contrast premium theme for the SmartCity console.
 *
 * <p>Emerald and warm accents on a charcoal/graphite canvas, with crisp
 * off-white text. Blue and cyan families are deliberately excluded so every
 * label, badge and selected row is legible on standard terminals.</p>
 */
public final class TuiTheme {

    public static final String CANVAS = "#0F1419";
    public static final String PANEL = "#171E26";
    public static final String PANEL_ALT = "#1F2832";
    public static final String HEADER = "#1B2621";
    public static final String FOOTER = "#141B22";
    public static final String BORDER = "#33423C";
    public static final String BORDER_BRIGHT = "#34D399";
    public static final String TEXT = "#F2F6F3";
    public static final String TEXT_SECONDARY = "#C4D1C8";
    public static final String TEXT_MUTED = "#8FA398";

    public static final String ACCENT = "#34D399";
    public static final String SUCCESS = "#34D399";
    public static final String WARNING = "#FBBF24";
    public static final String ERROR = "#FB7185";
    public static final String CRITICAL = "#F43F5E";
    public static final String VIOLET = "#C084FC";
    public static final String TEAL = "#2DD4BF";
    public static final String AMBER = "#F59E0B";
    public static final String LIME = "#A3E635";

    private static final String BOLD = "\u001B[1m";
    private static final String RESET_BOLD = "\u001B[22m";
    private static final String RESET_FOREGROUND = "\u001B[39m";

    private final boolean enabled;
    private final Sgr canvas;

    public TuiTheme(boolean enabled) {
        this.enabled = enabled;
        this.canvas = Sgr.foreground(CANVAS);
    }

    public boolean enabled() {
        return enabled;
    }

    public String enter() {
        return enabled ? canvas.on() : "";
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

    public String lime(String text) {
        return foreground(text, LIME);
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

    /**
     * Selected menu/table/form item: emerald foreground with bold text only.
     * Navigation never fills the row with a background color.
     */
    public String selected(String text) {
        return wrapBold(text, ACCENT);
    }

    /** Focused form row: emerald bold text without a background fill. */
    public String highlight(String text) {
        return wrapBold(text, ACCENT);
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
        return segment(text, LIME, PANEL_ALT, true);
    }

    /**
     * Picocli help palette built from the same emerald/warm theme.
     */
    public static Help.ColorScheme helpColorScheme(boolean enabled) {
        if (!enabled) {
            return Help.defaultColorScheme(Help.Ansi.OFF);
        }
        return new Help.ColorScheme.Builder(Help.Ansi.ON)
                .commands(helpStyle(ACCENT))
                .options(helpStyle(LIME))
                .parameters(helpStyle(WARNING))
                .optionParams(helpStyle(TEXT_SECONDARY))
                .errors(helpStyle(ERROR))
                .build();
    }

    private static Help.Ansi.IStyle helpStyle(String hex) {
        Sgr foreground = Sgr.foreground(hex);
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
        return BOLD + Sgr.foreground(hex).on() + text + RESET_BOLD + RESET_FOREGROUND;
    }

    private String foreground(String text, String hex) {
        if (!enabled) {
            return text;
        }
        return Sgr.foreground(hex).on() + text + RESET_FOREGROUND;
    }

    private String segment(String text, String foregroundHex, String backgroundHex, boolean bold) {
        if (!enabled) {
            return text;
        }
        StringBuilder result = new StringBuilder();
        if (bold) {
            result.append(BOLD);
        }
        result.append(Sgr.foreground(foregroundHex).on());
        result.append(Sgr.background(backgroundHex).on());
        result.append(text);
        result.append(canvas.on());
        result.append(RESET_FOREGROUND);
        if (bold) {
            result.append(RESET_BOLD);
        }
        return result.toString();
    }

    /** ANSI SGR builder for hex colors. */
    private record Sgr(String on) {

        static Sgr foreground(String hex) {
            return new Sgr("\u001B[38;2;" + rgb(hex) + "m");
        }

        static Sgr background(String hex) {
            return new Sgr("\u001B[48;2;" + rgb(hex) + "m");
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
