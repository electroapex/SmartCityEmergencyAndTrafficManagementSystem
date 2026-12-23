package com.smartcity.cli.formatters;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Objects;

/**
 * Immutable tabular data with a fixed number of columns.
 */
public final class Table {

    private final List<String> headers;
    private final List<List<String>> rows;

    private Table(List<String> headers, List<List<String>> rows) {
        this.headers = List.copyOf(headers);
        this.rows = rows.stream().map(List::copyOf).toList();
    }

    public static Builder builder(String... headers) {
        return new Builder(Arrays.asList(headers));
    }

    public List<String> headers() {
        return headers;
    }

    public List<List<String>> rows() {
        return rows;
    }

    public static final class Builder {

        private final List<String> headers;
        private final List<List<String>> rows = new ArrayList<>();

        private Builder(List<String> headers) {
            if (headers == null || headers.isEmpty()) {
                throw new IllegalArgumentException("A table needs at least one column");
            }
            this.headers = headers.stream().map(header -> Objects.requireNonNull(header, "header")).toList();
        }

        public Builder row(String... cells) {
            Objects.requireNonNull(cells, "cells");
            if (cells.length != headers.size()) {
                throw new IllegalArgumentException(
                        "Expected " + headers.size() + " cells but got " + cells.length);
            }
            rows.add(List.of(cells));
            return this;
        }

        public Table build() {
            return new Table(headers, rows);
        }
    }
}
