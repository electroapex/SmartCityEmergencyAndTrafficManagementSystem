package com.smartcity.cli.formatters;

import com.smartcity.common.utilities.AnsiStyle;
import com.smartcity.common.utilities.TextWidth;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class TableFormatterTest {

    private final TableFormatter plain = new TableFormatter(new AnsiStyle(false));

    @Test
    void alignsColumnsToTheWidestCell() {
        String rendered = plain.format(Table.builder("Name", "Age")
                .row("Alice", "30")
                .row("Bob", "7")
                .build());

        String newLine = System.lineSeparator();
        assertEquals(
                "Name   Age" + newLine
                        + "-----  ---" + newLine
                        + "Alice  30" + newLine
                        + "Bob    7" + newLine,
                rendered);
    }

    @Test
    void ignoresAnsiSequencesWhenCalculatingWidth() {
        AnsiStyle color = new AnsiStyle(true);
        TableFormatter colored = new TableFormatter(color);

        String rendered = colored.format(Table.builder("Status", "Note")
                .row(color.green("UP"), "ok")
                .row("DOWN", "failed")
                .build());

        String newLine = System.lineSeparator();
        assertEquals(
                "Status  Note" + newLine
                        + "------  ------" + newLine
                        + "UP      ok" + newLine
                        + "DOWN    failed" + newLine,
                TextWidth.stripAnsi(rendered));
    }

    @Test
    void rejectsRowsWithTheWrongNumberOfCells() {
        Table.Builder builder = Table.builder("A", "B");

        assertThrows(IllegalArgumentException.class, () -> builder.row("only-one"));
    }

    @Test
    void rejectsEmptyHeaders() {
        assertThrows(IllegalArgumentException.class, () -> Table.builder());
    }
}
