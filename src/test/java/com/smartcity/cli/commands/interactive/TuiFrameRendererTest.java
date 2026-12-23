package com.smartcity.cli.commands.interactive;

import com.smartcity.cli.interactive.KeyStroke;
import com.smartcity.common.utilities.TextWidth;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class TuiFrameRendererTest {

    private final TuiFrameRenderer renderer = new TuiFrameRenderer(
            new com.smartcity.cli.formatters.TuiTheme(false));

    @Test
    void rendersAFullFrameWithBreadcrumbAndWidth() {
        TuiScreen root = new StubScreen("Root", List.of("root body"), "root status");
        TuiScreen child = new StubScreen("Child", List.of("child body"), "child status");

        String frame = renderer.render(List.of(root, child), 100, 30);

        List<String> lines = frame.lines().toList();
        assertEquals(30, lines.size());
        for (String line : lines) {
            assertEquals(100, TextWidth.visibleLength(line), line);
        }
        assertTrue(frame.contains("Root  ›  Child"));
        assertTrue(frame.contains("child body"));
        assertTrue(frame.contains("child status"));
    }

    @Test
    void truncatesOverlongBodyLines() {
        TuiScreen screen = new StubScreen("Root", List.of("x".repeat(200)), "");

        String frame = renderer.render(List.of(screen), 80, 20);

        assertTrue(frame.contains("…"));
        for (String line : frame.lines().toList()) {
            assertEquals(80, TextWidth.visibleLength(line), line);
        }
    }

    @Test
    void reportsTooSmallTerminals() {
        TuiScreen screen = new StubScreen("Root", List.of("body"), "");

        String frame = renderer.render(List.of(screen), 40, 10);

        assertTrue(frame.contains("Terminal too small"));
    }

    private record StubScreen(String title, List<String> body, String status) implements TuiScreen {
        @Override
        public List<String> body(int width, int height) {
            return body;
        }

        @Override
        public ScreenResult handle(KeyStroke key) {
            return ScreenResult.none();
        }

        @Override
        public String statusMessage() {
            return status;
        }
    }
}
