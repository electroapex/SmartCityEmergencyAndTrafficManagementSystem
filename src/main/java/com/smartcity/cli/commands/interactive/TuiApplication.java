package com.smartcity.cli.commands.interactive;

import com.smartcity.cli.formatters.TuiTheme;
import com.smartcity.cli.interactive.KeyReader;
import com.smartcity.cli.interactive.KeyStroke;
import com.smartcity.cli.interactive.TerminalKey;
import com.smartcity.common.exceptions.InteractiveException;
import org.jline.terminal.Attributes;
import org.jline.terminal.Terminal;
import org.jline.terminal.TerminalBuilder;

import java.io.IOException;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Deque;
import java.util.List;
import java.util.Objects;

/**
 * Full-screen interactive console. Owns the alternate screen, raw mode and the
 * screen stack; individual screens only render a body and return navigation
 * results.
 */
public final class TuiApplication {

    private static final String ENTER_SCREEN = "\u001B[?1049h\u001B[?25l";
    private static final String EXIT_SCREEN = "\u001B[?25h\u001B[?1049l";
    private static final String HOME = "\u001B[H";
    private static final String CLEAR_TO_END = "\u001B[J";

    private final TuiContext context;

    public TuiApplication(TuiContext context) {
        this.context = Objects.requireNonNull(context, "context");
    }

    public void run() {
        if (System.console() == null) {
            throw new InteractiveException("The interactive console requires a terminal.");
        }
        TuiTheme theme = ScreenSupport.style(context);
        Terminal terminal = null;
        Attributes original = null;
        try {
            terminal = TerminalBuilder.builder().system(true).build();
            if (isDumb(terminal)) {
                throw new InteractiveException(
                        "The interactive console requires an ANSI-capable terminal.");
            }
            original = terminal.enterRawMode();
            terminal.writer().print(ENTER_SCREEN + theme.enter());
            terminal.writer().flush();
            loop(terminal, theme);
        } catch (IOException exception) {
            throw new InteractiveException(
                    "Unable to run the interactive console: " + exception.getMessage(), exception);
        } finally {
            if (terminal != null) {
                terminal.writer().print(theme.exit() + EXIT_SCREEN);
                terminal.writer().flush();
                if (original != null) {
                    terminal.setAttributes(original);
                }
                try {
                    terminal.close();
                } catch (IOException ignored) {
                    // The screen and attributes are already restored.
                }
            }
        }
    }

    private void loop(Terminal terminal, TuiTheme theme) throws IOException {
        Deque<TuiScreen> stack = new ArrayDeque<>();
        stack.push(new DashboardScreen(context));
        TuiFrameRenderer renderer = new TuiFrameRenderer(theme);
        boolean running = true;

        while (running) {
            var size = terminal.getSize();
            List<TuiScreen> rootToTop = new ArrayList<>(stack);
            Collections.reverse(rootToTop);
            terminal.writer().print(HOME + CLEAR_TO_END
                    + renderer.render(rootToTop, size.getColumns(), size.getRows()));
            terminal.writer().flush();

            KeyStroke key = KeyReader.read((org.jline.utils.NonBlockingReader) terminal.reader());
            if (key.key() == TerminalKey.INTERRUPT) {
                break;
            }
            running = apply(stack.peek().handle(key), stack);
        }
    }

    private static boolean apply(ScreenResult result, Deque<TuiScreen> stack) {
        return switch (result) {
            case ScreenResult.None ignored -> true;
            case ScreenResult.Push push -> {
                stack.push(push.screen());
                yield true;
            }
            case ScreenResult.Pop ignored -> {
                if (stack.size() > 1) {
                    stack.pop();
                }
                yield true;
            }
            case ScreenResult.Replace replace -> {
                if (stack.size() > 1) {
                    stack.pop();
                }
                stack.push(replace.screen());
                yield true;
            }
            case ScreenResult.Exit ignored -> false;
        };
    }

    private static boolean isDumb(Terminal terminal) {
        String type = terminal.getType();
        return type == null || type.startsWith("dumb");
    }
}
