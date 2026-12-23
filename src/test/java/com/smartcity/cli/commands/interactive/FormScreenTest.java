package com.smartcity.cli.commands.interactive;

import com.smartcity.cli.interactive.KeyStroke;
import com.smartcity.cli.interactive.TerminalKey;
import com.smartcity.cli.formatters.TuiTheme;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class FormScreenTest {

    private final TuiTheme plain = new TuiTheme(false);

    @Test
    void editsTextChoosesAnOptionAndSubmits() {
        AtomicReference<Map<String, Object>> submitted = new AtomicReference<>();
        FormScreen form = form(submitted, new AtomicBoolean());

        form.handle(KeyStroke.character('A'));
        form.handle(KeyStroke.character('l'));
        form.handle(KeyStroke.character('i'));
        form.handle(KeyStroke.of(TerminalKey.TAB));
        form.handle(KeyStroke.of(TerminalKey.RIGHT));
        form.handle(KeyStroke.of(TerminalKey.ENTER));
        form.handle(KeyStroke.of(TerminalKey.ENTER));

        assertEquals("Ali", submitted.get().get("name"));
        assertEquals("blue", submitted.get().get("color"));
    }

    @Test
    void requiredFieldsBlockSubmission() {
        AtomicReference<Map<String, Object>> submitted = new AtomicReference<>();
        FormScreen form = form(submitted, new AtomicBoolean());

        form.handle(KeyStroke.of(TerminalKey.TAB));
        form.handle(KeyStroke.of(TerminalKey.TAB));
        form.handle(KeyStroke.of(TerminalKey.ENTER));

        assertNull(submitted.get());
        assertTrue(form.statusMessage().contains("fix"));
    }

    @Test
    void escapeCancelsTheForm() {
        AtomicBoolean cancelled = new AtomicBoolean();
        FormScreen form = form(new AtomicReference<>(), cancelled);

        form.handle(KeyStroke.of(TerminalKey.ESCAPE));

        assertTrue(cancelled.get());
    }

    @Test
    void backspaceEditsTheFocusedText() {
        FormScreen form = form(new AtomicReference<>(), new AtomicBoolean());

        form.handle(KeyStroke.character('A'));
        form.handle(KeyStroke.character('b'));
        form.handle(KeyStroke.of(TerminalKey.BACKSPACE));
        form.handle(KeyStroke.character('c'));

        assertEquals("Ac", form.text("name"));
    }

    @Test
    void shiftTabMovesBackToThePreviousField() {
        FormScreen form = form(new AtomicReference<>(), new AtomicBoolean());

        form.handle(KeyStroke.of(TerminalKey.TAB));
        form.handle(KeyStroke.of(TerminalKey.SHIFT_TAB));
        form.handle(KeyStroke.character('X'));

        assertEquals("X", form.text("name"));
    }

    @Test
    void choiceFieldsSupportArrowEditing() {
        AtomicReference<Map<String, Object>> submitted = new AtomicReference<>();
        FormScreen form = form(submitted, new AtomicBoolean());

        form.handle(KeyStroke.character('A'));
        form.handle(KeyStroke.of(TerminalKey.TAB));
        form.handle(KeyStroke.of(TerminalKey.RIGHT));
        form.handle(KeyStroke.of(TerminalKey.RIGHT));
        form.handle(KeyStroke.of(TerminalKey.LEFT));
        form.handle(KeyStroke.of(TerminalKey.ENTER));
        form.handle(KeyStroke.of(TerminalKey.ENTER));

        assertEquals("blue", submitted.get().get("color"));
    }

    @Test
    void upAndDownMoveBetweenTextAndChoiceFields() {
        FormScreen form = form(new AtomicReference<>(), new AtomicBoolean());

        form.handle(KeyStroke.of(TerminalKey.DOWN));
        form.handle(KeyStroke.of(TerminalKey.UP));
        form.handle(KeyStroke.character('A'));

        assertEquals("A", form.text("name"));
    }

    @Test
    void rendersFieldsAndButtons() {
        FormScreen form = form(new AtomicReference<>(), new AtomicBoolean());

        List<String> body = form.body(80, 20);

        assertFalse(body.isEmpty());
        assertTrue(body.get(0).contains("Name"));
        assertTrue(body.stream().anyMatch(line -> line.contains("[ Submit ]")));
    }

    private FormScreen form(
            AtomicReference<Map<String, Object>> submitted, AtomicBoolean cancelled) {
        return new FormScreen(
                "Test Form",
                List.of(
                        TextField.required("name", "Name"),
                        new ChoiceField<>("color", "Color", true,
                                List.of("red", "blue"), value -> value)),
                form -> {
                    submitted.set(form.values());
                    return ScreenResult.none();
                },
                () -> {
                    cancelled.set(true);
                    return ScreenResult.none();
                },
                plain);
    }
}
