package com.smartcity.cli.commands.interactive;

import com.smartcity.cli.interactive.KeyStroke;
import com.smartcity.cli.interactive.TerminalKey;
import com.smartcity.cli.formatters.TuiTheme;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;
import java.util.stream.IntStream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class TableScreenTest {

    private final TuiTheme plain = new TuiTheme(false);
    private final List<String> rows = IntStream.rangeClosed(1, 20)
            .mapToObj(index -> "R-" + index)
            .toList();

    @Test
    void paginatesAndShowsTheCurrentPage() {
        TableScreen<String> table = table(rows, new AtomicReference<>(), new AtomicBoolean());

        List<String> body = table.body(80, 20);

        assertTrue(body.get(0).contains("Page 1/3"));
        assertTrue(body.get(0).contains("Records 1-8 of 20"));
        assertTrue(body.stream().anyMatch(line -> line.contains("R-1")));
        assertTrue(body.stream().anyMatch(line -> line.contains("R-8")));
        assertFalse(body.stream().anyMatch(line -> line.contains("R-9")));
    }

    @Test
    void pageDownMovesToTheNextPage() {
        AtomicReference<String> selected = new AtomicReference<>();
        TableScreen<String> table = table(rows, selected, new AtomicBoolean());

        table.handle(KeyStroke.of(TerminalKey.PAGE_DOWN));
        table.handle(KeyStroke.of(TerminalKey.ENTER));

        assertEquals("R-9", selected.get());
    }

    @Test
    void endAndHomeJumpToTheBoundaries() {
        AtomicReference<String> selected = new AtomicReference<>();
        TableScreen<String> table = table(rows, selected, new AtomicBoolean());

        table.handle(KeyStroke.of(TerminalKey.END));
        table.handle(KeyStroke.of(TerminalKey.ENTER));
        assertEquals("R-20", selected.get());

        table.handle(KeyStroke.of(TerminalKey.HOME));
        table.handle(KeyStroke.of(TerminalKey.ENTER));
        assertEquals("R-1", selected.get());
    }

    @Test
    void downArrowMovesOneRow() {
        AtomicReference<String> selected = new AtomicReference<>();
        TableScreen<String> table = table(rows, selected, new AtomicBoolean());

        table.handle(KeyStroke.of(TerminalKey.DOWN));
        table.handle(KeyStroke.of(TerminalKey.ENTER));

        assertEquals("R-2", selected.get());
    }

    @Test
    void emptyTableShowsEmptyStateAndBackWorks() {
        AtomicBoolean backed = new AtomicBoolean();
        TableScreen<String> table = table(List.of(), new AtomicReference<>(), backed);

        List<String> body = table.body(80, 20);
        table.handle(KeyStroke.of(TerminalKey.LEFT));

        assertTrue(body.stream().anyMatch(line -> line.contains("No records found")));
        assertTrue(backed.get());
    }

    @Test
    void boxedTableFitsInsideTheAvailableWidth() {
        TableScreen<String> table = new TableScreen<>(
                "Wide Table",
                () -> List.of("Gulberg Main Boulevard", "Model Town Link Road"),
                List.of(
                        TableColumn.of("ID", value -> value),
                        TableColumn.of("Status", value -> "OPEN"),
                        TableColumn.of("Distance", value -> "12.50 km")),
                row -> ScreenResult.none(),
                ScreenResult::pop,
                plain);

        List<String> body = table.body(100, 20);

        for (String line : body) {
            assertTrue(line.length() <= 100, () -> "line exceeds width: " + line);
        }
        assertTrue(body.stream().anyMatch(line -> line.contains("┌") && line.contains("┐")));
        assertTrue(body.stream().anyMatch(line -> line.contains("100-char table")));
    }

    private TableScreen<String> table(
            List<String> data, AtomicReference<String> selected, AtomicBoolean backed) {
        return new TableScreen<>(
                "Test Table",
                () -> data,
                List.of(TableColumn.of("ID", value -> value)),
                row -> {
                    selected.set(row);
                    return ScreenResult.none();
                },
                () -> {
                    backed.set(true);
                    return ScreenResult.none();
                },
                plain);
    }
}
