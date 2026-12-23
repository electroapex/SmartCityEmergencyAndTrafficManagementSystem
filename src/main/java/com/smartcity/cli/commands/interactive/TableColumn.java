package com.smartcity.cli.commands.interactive;

import java.util.Objects;
import java.util.function.Function;

/**
 * One table column: a header plus a value extractor.
 */
public record TableColumn<T>(String header, Function<T, String> value) {

    public TableColumn {
        header = Objects.requireNonNull(header, "header");
        value = Objects.requireNonNull(value, "value");
    }

    public static <T> TableColumn<T> of(String header, Function<T, String> value) {
        return new TableColumn<>(header, value);
    }
}
