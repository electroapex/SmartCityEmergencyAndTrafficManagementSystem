package com.smartcity.cli.commands.interactive;

import com.smartcity.cli.interactive.KeyStroke;
import com.smartcity.cli.interactive.TerminalKey;
import com.smartcity.cli.formatters.TuiTheme;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class MenuScreenTest {

    private final TuiTheme plain = new TuiTheme(false);

    @Test
    void movesDownAndUpWithWrapping() {
        AtomicReference<String> chosen = new AtomicReference<>();
        MenuScreen menu = menu(chosen);

        menu.handle(KeyStroke.of(TerminalKey.UP));
        menu.handle(KeyStroke.of(TerminalKey.ENTER));
        assertEquals("two", chosen.get());

        menu.handle(KeyStroke.of(TerminalKey.DOWN));
        menu.handle(KeyStroke.of(TerminalKey.ENTER));
        assertEquals("one", chosen.get());
    }

    @Test
    void qAndLeftTriggerBack() {
        AtomicBoolean backed = new AtomicBoolean();
        MenuScreen menu = new MenuScreen(
                "Test",
                List.of(MenuItem.of("one", "", () -> ScreenResult.none())),
                () -> {
                    backed.set(true);
                    return ScreenResult.none();
                },
                plain);

        menu.handle(KeyStroke.character('q'));
        assertTrue(backed.get());

        backed.set(false);
        menu.handle(KeyStroke.of(TerminalKey.LEFT));
        assertTrue(backed.get());
    }

    @Test
    void rendersSelectionAndScrollingCounter() {
        MenuScreen menu = new MenuScreen(
                "Test",
                List.of(
                        MenuItem.of("one", "first", () -> ScreenResult.none()),
                        MenuItem.of("two", "second", () -> ScreenResult.none()),
                        MenuItem.of("three", "third", () -> ScreenResult.none()),
                        MenuItem.of("four", "fourth", () -> ScreenResult.none()),
                        MenuItem.of("five", "fifth", () -> ScreenResult.none())),
                ScreenResult::none,
                plain);

        List<String> body = menu.body(60, 3);

        assertEquals(3, body.size());
        assertTrue(body.get(0).contains("▸") && body.get(0).contains("one"));
        assertTrue(body.get(2).contains("1–2 of 5"));
        assertFalse(body.get(0).contains("five"));
    }

    private MenuScreen menu(AtomicReference<String> chosen) {
        return new MenuScreen(
                "Test",
                List.of(
                        MenuItem.of("one", "first", () -> {
                            chosen.set("one");
                            return ScreenResult.none();
                        }),
                        MenuItem.of("two", "second", () -> {
                            chosen.set("two");
                            return ScreenResult.none();
                        })),
                ScreenResult::none,
                plain);
    }
}
