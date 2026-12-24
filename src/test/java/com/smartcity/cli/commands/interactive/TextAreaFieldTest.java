package com.smartcity.cli.commands.interactive;

import com.smartcity.cli.formatters.TuiTheme;
import com.smartcity.cli.interactive.KeyStroke;
import com.smartcity.cli.interactive.TerminalKey;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class TextAreaFieldTest {

    private final TuiTheme plain = new TuiTheme(false);

    @Test
    void editsMultipleLinesWithCursorAndBackspace() {
        TextAreaField field = TextAreaField.optional("message", "Message");

        field.handleKey(KeyStroke.character('A'));
        field.handleKey(KeyStroke.character('B'));
        field.handleKey(KeyStroke.of(TerminalKey.ENTER));
        field.handleKey(KeyStroke.character('C'));
        assertEquals("AB\nC", field.value());
        assertEquals(2, field.lineCount());
        assertTrue(field.displayValue(true).contains("▏"));
        assertTrue(field.displayValue(false).contains("\n"));

        field.handleKey(KeyStroke.of(TerminalKey.HOME));
        field.handleKey(KeyStroke.of(TerminalKey.RIGHT));
        field.handleKey(KeyStroke.of(TerminalKey.BACKSPACE));
        assertEquals("B\nC", field.value());
        field.handleKey(KeyStroke.of(TerminalKey.END));
        field.handleKey(KeyStroke.of(TerminalKey.BACKSPACE));
        field.handleKey(KeyStroke.of(TerminalKey.BACKSPACE));
        assertEquals("B", field.value());
    }

    @Test
    void validatesOptionalRequiredAndCustomRules() {
        TextAreaField optional = TextAreaField.optional("message", "Message");
        optional.validate();
        assertNull(optional.error());
        assertEquals("(empty)", optional.displayValue(false));

        TextAreaField required = TextAreaField.required("message", "Message");
        required.validate();
        assertNotNull(required.error());

        TextAreaField binary = TextAreaField.optional("bits", "Bits",
                value -> value.chars().allMatch(bit -> bit == '0' || bit == '1')
                        ? null : "Only 0 and 1 are allowed");
        binary.validate();
        assertNull(binary.error());
        binary.handleKey(KeyStroke.character('2'));
        binary.validate();
        assertNotNull(binary.error());
    }

    @Test
    void formKeepsEnterForNewlinesAndTabForNavigation() {
        AtomicReference<Object> submitted = new AtomicReference<>();
        FormScreen form = new FormScreen(
                "Multiline Form",
                List.of(
                        TextAreaField.optional("message", "Message"),
                        new ChoiceField<>("mode", "Mode", true,
                                List.of("one", "two"), value -> value)),
                screen -> {
                    submitted.set(screen.text("message"));
                    return ScreenResult.none();
                },
                ScreenResult::pop,
                plain);

        form.handle(KeyStroke.character('H'));
        form.handle(KeyStroke.character('i'));
        form.handle(KeyStroke.of(TerminalKey.ENTER));
        form.handle(KeyStroke.character('!'));
        assertEquals("Hi\n!", form.text("message"));
        assertNull(submitted.get());

        List<String> body = form.body(80, 20);
        assertTrue(body.get(0).contains("Hi"));
        assertTrue(body.get(1).contains("!"));
        assertFalse(body.get(1).contains("›"));

        form.handle(KeyStroke.of(TerminalKey.TAB));
        form.handle(KeyStroke.of(TerminalKey.TAB));
        ScreenResult result = form.handle(KeyStroke.of(TerminalKey.ENTER));
        assertTrue(result instanceof ScreenResult.None);
    }

    @Test
    void longMultilineValuesAreCappedInFormBody() {
        FormScreen form = new FormScreen(
                "Long",
                List.of(TextAreaField.optional("message", "Message")),
                screen -> ScreenResult.none(),
                ScreenResult::pop,
                plain);
        for (int line = 0; line < 8; line++) {
            form.handle(KeyStroke.character('x'));
            form.handle(KeyStroke.of(TerminalKey.ENTER));
        }
        String rendered = String.join("\n", form.body(80, 20));
        assertTrue(rendered.contains("more line(s)"));
        assertTrue(rendered.contains("[ Submit ]"));
    }
}
