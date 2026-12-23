package com.smartcity.cli.commands.interactive;

import com.smartcity.cli.interactive.KeyStroke;
import com.smartcity.cli.interactive.TerminalKey;
import com.smartcity.cli.formatters.TuiTheme;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ConfirmationScreenTest {

    private final TuiTheme plain = new TuiTheme(false);

    @Test
    void enterOnYesRunsTheYesAction() {
        AtomicBoolean yes = new AtomicBoolean();
        AtomicBoolean no = new AtomicBoolean();
        ConfirmationScreen screen = screen(yes, no);

        screen.handle(KeyStroke.of(TerminalKey.RIGHT));
        screen.handle(KeyStroke.of(TerminalKey.ENTER));

        assertTrue(yes.get());
        assertFalse(no.get());
    }

    @Test
    void escapeRunsTheNoAction() {
        AtomicBoolean yes = new AtomicBoolean();
        AtomicBoolean no = new AtomicBoolean();
        ConfirmationScreen screen = screen(yes, no);

        screen.handle(KeyStroke.of(TerminalKey.ESCAPE));

        assertFalse(yes.get());
        assertTrue(no.get());
    }

    @Test
    void letterShortcutsConfirmAndCancel() {
        AtomicBoolean yes = new AtomicBoolean();
        AtomicBoolean no = new AtomicBoolean();

        screen(yes, no).handle(KeyStroke.character('y'));
        assertTrue(yes.get());

        screen(yes, no).handle(KeyStroke.character('n'));
        assertTrue(no.get());
    }

    @Test
    void rendersTheMessageAndButtons() {
        List<String> body = screen(new AtomicBoolean(), new AtomicBoolean()).body(60, 10);

        assertTrue(body.stream().anyMatch(line -> line.contains("Are you sure?")));
        assertTrue(body.stream().anyMatch(line -> line.contains("[ Yes ]")));
        assertTrue(body.stream().anyMatch(line -> line.contains("[ No ]")));
    }

    private ConfirmationScreen screen(AtomicBoolean yes, AtomicBoolean no) {
        return new ConfirmationScreen(
                "Confirm",
                List.of("Are you sure?"),
                "Yes",
                "No",
                false,
                () -> {
                    yes.set(true);
                    return ScreenResult.none();
                },
                () -> {
                    no.set(true);
                    return ScreenResult.none();
                },
                plain);
    }
}
