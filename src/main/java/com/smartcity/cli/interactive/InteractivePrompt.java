package com.smartcity.cli.interactive;

import com.smartcity.common.exceptions.InteractiveException;
import org.jline.terminal.Attributes;
import org.jline.terminal.Terminal;
import org.jline.terminal.TerminalBuilder;

import java.io.IOException;
import java.io.Reader;
import java.util.List;
import java.util.Objects;

/**
 * Inline arrow-key prompts for commands that need several inputs.
 *
 * <p>Navigation follows the project convention: up/down moves, right or enter
 * selects, left, escape or backspace goes back, and {@code q} cancels. The
 * prompt is inline (it redraws only its own block), not a full-screen TUI.</p>
 *
 * <p>The underlying terminal is opened lazily and reused across prompts. Close
 * this component when the owning application shuts down.</p>
 */
public final class InteractivePrompt implements AutoCloseable {

    private static final String NEW_LINE = System.lineSeparator();
    private static final String CLEAR_FROM_CURSOR = "\r\u001B[J";

    private Terminal terminal;

    public PromptResult select(String title, List<String> options) {
        Objects.requireNonNull(title, "title");
        Objects.requireNonNull(options, "options");
        if (options.isEmpty()) {
            throw new IllegalArgumentException("options must not be empty");
        }
        List<String> labels = options.stream()
                .map(option -> Objects.requireNonNull(option, "option"))
                .toList();

        Terminal session = terminal();
        if (isDumb(session)) {
            throw new InteractiveException(
                    "Interactive prompts require an ANSI-capable terminal; none is available.");
        }

        Attributes original = session.enterRawMode();
        try {
            return runSelection(session, title, labels);
        } catch (IOException exception) {
            throw new InteractiveException("Unable to read from the terminal: " + exception.getMessage(), exception);
        } finally {
            session.setAttributes(original);
        }
    }

    public PromptResult confirm(String title) {
        PromptResult result = select(title, List.of("Yes", "No"));
        if (!result.hasValue()) {
            return result;
        }
        return PromptResult.value("Yes".equalsIgnoreCase(result.value()) ? "yes" : "no");
    }

    private PromptResult runSelection(Terminal session, String title, List<String> options) throws IOException {
        SelectionModel model = new SelectionModel(options.size());
        int renderedLines = draw(session, title, options, model, 0);
        Reader reader = session.reader();

        while (true) {
            KeyStroke stroke = KeyReader.read(reader);
            TerminalKey key = stroke.key();
            if (key == TerminalKey.CHARACTER) {
                key = switch (Character.toLowerCase(stroke.character())) {
                    case 'q' -> {
                        finish(session, title, "(cancelled)", renderedLines);
                        yield null;
                    }
                    case 'k' -> TerminalKey.UP;
                    case 'j' -> TerminalKey.DOWN;
                    case 'h' -> TerminalKey.LEFT;
                    case 'l' -> TerminalKey.RIGHT;
                    default -> TerminalKey.UNKNOWN;
                };
                if (key == null) {
                    return PromptResult.cancelled();
                }
            }

            switch (key) {
                case UP -> model.moveUp();
                case DOWN -> model.moveDown();
                case RIGHT, ENTER -> {
                    String selected = options.get(model.selectedIndex());
                    finish(session, title, selected, renderedLines);
                    return PromptResult.value(selected);
                }
                case LEFT, ESCAPE, BACKSPACE -> {
                    finish(session, title, "(back)", renderedLines);
                    return PromptResult.back();
                }
                default -> {
                    // Ignore unrecognized keys and keep the prompt open.
                }
            }
            renderedLines = draw(session, title, options, model, renderedLines);
        }
    }

    private int draw(
            Terminal session,
            String title,
            List<String> options,
            SelectionModel model,
            int previousLines) {

        StringBuilder rendered = new StringBuilder();
        if (previousLines > 0) {
            rendered.append("\u001B[").append(previousLines).append('A');
        }
        rendered.append(CLEAR_FROM_CURSOR);
        rendered.append(title).append(NEW_LINE);
        for (int index = 0; index < options.size(); index++) {
            boolean selected = index == model.selectedIndex();
            rendered.append(selected ? " > " : "   ").append(options.get(index)).append(NEW_LINE);
        }
        rendered.append("   up/down move  right/enter select  left/esc back  q quit").append(NEW_LINE);

        session.writer().print(rendered);
        session.writer().flush();
        return options.size() + 2;
    }

    private void finish(Terminal session, String title, String value, int renderedLines) {
        clear(session, renderedLines);
        session.writer().println(title + " " + value);
        session.writer().flush();
    }

    private void clear(Terminal session, int lines) {
        if (lines <= 0) {
            return;
        }
        session.writer().print("\u001B[" + lines + "A" + CLEAR_FROM_CURSOR);
        session.writer().flush();
    }

    private Terminal terminal() {
        if (terminal == null) {
            try {
                terminal = TerminalBuilder.builder().system(true).build();
            } catch (IOException exception) {
                throw new InteractiveException("Unable to open the terminal: " + exception.getMessage(), exception);
            }
        }
        return terminal;
    }

    private static boolean isDumb(Terminal session) {
        String type = session.getType();
        return type == null || type.startsWith("dumb");
    }

    @Override
    public void close() {
        if (terminal != null) {
            try {
                terminal.close();
            } catch (IOException ignored) {
                // Nothing useful can be done while shutting down.
            } finally {
                terminal = null;
            }
        }
    }
}
