package com.smartcity.cli.commands.interactive;

import java.time.Instant;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

/**
 * Small formatting helpers shared by the interactive screens.
 */
public final class TuiFormats {

    private static final DateTimeFormatter TIMESTAMP =
            DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm").withZone(ZoneOffset.UTC);

    private TuiFormats() {
    }

    public static String timestamp(Instant value) {
        return value == null ? "-" : TIMESTAMP.format(value);
    }

    public static String yesNo(boolean value) {
        return value ? "yes" : "no";
    }

    public static String percent(double ratio) {
        return String.format(Locale.ROOT, "%.0f%%", ratio * 100);
    }

    public static String bytes(long bytes) {
        return com.smartcity.common.utilities.HumanReadable.bytes(bytes);
    }
}
