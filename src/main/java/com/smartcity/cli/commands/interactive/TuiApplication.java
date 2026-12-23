package com.smartcity.cli.commands.interactive;

import com.smartcity.cli.commands.CommandRunner;
import com.smartcity.cli.formatters.Output;
import com.smartcity.cli.interactive.KeyReader;
import com.smartcity.cli.interactive.KeyStroke;
import com.smartcity.cli.interactive.TerminalKey;
import com.smartcity.common.exceptions.InteractiveException;
import com.smartcity.common.utilities.AnsiStyle;
import org.jline.terminal.Attributes;
import org.jline.terminal.Terminal;
import org.jline.terminal.TerminalBuilder;
import picocli.CommandLine.Model.CommandSpec;
import picocli.CommandLine.Model.OptionSpec;
import picocli.CommandLine.Model.PositionalParamSpec;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * Full-screen, alternate-buffer command browser.
 *
 * <p>This is the only place that writes directly to the terminal instead of
 * through {@link Output}, because it owns the screen and cursor during its
 * lifetime. The alternate buffer is always restored, including on failure.</p>
 *
 * <p>Pressing {@code r} on a leaf with no required arguments runs it through a
 * fresh {@link CommandRunner} on the normal screen, then returns to the
 * browser.</p>
 */
public final class TuiApplication {

    private static final String ENTER_SCREEN = "\u001B[?1049h\u001B[?25l";
    private static final String EXIT_SCREEN = "\u001B[?25h\u001B[?1049l";
    private static final String HOME = "\u001B[H";
    private static final String CLEAR_TO_END = "\u001B[J";

    private final CommandSpec rootSpec;
    private final AnsiStyle style;
    private final CommandRunner commandRunner;

    public TuiApplication(CommandSpec rootSpec, Output output, CommandRunner commandRunner) {
        this.rootSpec = Objects.requireNonNull(rootSpec, "rootSpec");
        this.style = new AnsiStyle(Objects.requireNonNull(output, "output").colorEnabled());
        this.commandRunner = Objects.requireNonNull(commandRunner, "commandRunner");
    }

    public void run() {
        Terminal terminal = null;
        Attributes original = null;
        try {
            terminal = TerminalBuilder.builder().system(true).build();
            if (isDumb(terminal)) {
                throw new InteractiveException(
                        "The interactive browser requires an ANSI-capable terminal.");
            }
            original = terminal.enterRawMode();
            terminal.writer().print(ENTER_SCREEN);
            terminal.writer().flush();
            loop(terminal, original);
        } catch (IOException exception) {
            throw new InteractiveException(
                    "Unable to run the interactive browser: " + exception.getMessage(), exception);
        } finally {
            if (terminal != null) {
                terminal.writer().print(EXIT_SCREEN);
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

    private void loop(Terminal terminal, Attributes cookedAttributes) throws IOException {
        TuiModel model = new TuiModel(CommandTree.from(rootSpec));
        TuiRenderer renderer = new TuiRenderer(style);
        boolean running = true;

        while (running) {
            var size = terminal.getSize();
            String frame = renderer.render(model, rootSpec, size.getColumns(), size.getRows());
            terminal.writer().print(HOME + CLEAR_TO_END + frame);
            terminal.writer().flush();

            KeyStroke stroke = KeyReader.read(terminal.reader());
            running = handle(terminal, model, stroke, cookedAttributes);
        }
    }

    private boolean handle(
            Terminal terminal, TuiModel model, KeyStroke stroke, Attributes cookedAttributes)
            throws IOException {
        TerminalKey key = stroke.key();

        if (model.helpVisible()) {
            if (key == TerminalKey.PAGE_UP) {
                model.scrollDetails(-5);
            } else if (key == TerminalKey.PAGE_DOWN) {
                model.scrollDetails(5);
            } else if (key == TerminalKey.ESCAPE || key == TerminalKey.ENTER
                    || (key == TerminalKey.CHARACTER
                    && Character.toLowerCase(stroke.character()) == 'h')) {
                model.toggleHelp();
            } else if (key == TerminalKey.CHARACTER
                    && Character.toLowerCase(stroke.character()) == 'q') {
                return false;
            }
            return true;
        }

        if (model.isSearching()) {
            switch (key) {
                case CHARACTER -> model.appendSearch(stroke.character());
                case BACKSPACE -> model.backspaceSearch();
                case ENTER -> model.commitSearch();
                case ESCAPE -> model.cancelSearch();
                case UP -> model.moveUp();
                case DOWN -> model.moveDown();
                case PAGE_UP -> model.scrollDetails(-5);
                case PAGE_DOWN -> model.scrollDetails(5);
                default -> {
                    // Ignore other keys while editing the filter.
                }
            }
            return true;
        }

        switch (key) {
            case UP -> model.moveUp();
            case DOWN -> model.moveDown();
            case RIGHT, ENTER -> model.enter();
            case LEFT, BACKSPACE -> model.back();
            case ESCAPE -> model.clearSearch();
            case PAGE_UP -> model.scrollDetails(-5);
            case PAGE_DOWN -> model.scrollDetails(5);
            case CHARACTER -> {
                return handleCharacter(terminal, model, stroke.character(), cookedAttributes);
            }
            default -> {
                // Ignore unimplemented keys.
            }
        }
        return true;
    }

    private boolean handleCharacter(
            Terminal terminal, TuiModel model, char character, Attributes cookedAttributes)
            throws IOException {
        return switch (Character.toLowerCase(character)) {
            case 'q' -> false;
            case '/' -> {
                model.beginSearch();
                yield true;
            }
            case 'h' -> {
                model.toggleHelp();
                yield true;
            }
            case 'j' -> {
                model.moveDown();
                yield true;
            }
            case 'k' -> {
                model.moveUp();
                yield true;
            }
            case 'l' -> {
                model.enter();
                yield true;
            }
            case 'b' -> {
                model.back();
                yield true;
            }
            case 'g' -> {
                while (model.back()) {
                    // Return to the root.
                }
                yield true;
            }
            case 'r' -> {
                runSelected(terminal, model, cookedAttributes);
                yield true;
            }
            default -> true;
        };
    }

    private void runSelected(
            Terminal terminal, TuiModel model, Attributes cookedAttributes) throws IOException {
        List<String> path = selectedPath(model);
        if (path.contains("interactive")) {
            model.setStatusMessage("You are already in the interactive browser.");
            return;
        }
        CommandSpec spec = CommandTree.resolve(rootSpec, path);
        if (!spec.subcommands().isEmpty()) {
            model.setStatusMessage("This is a command group; open it to choose a subcommand.");
            return;
        }
        List<String> required = requiredArguments(spec);
        if (!required.isEmpty()) {
            model.setStatusMessage(
                    "Required arguments: " + String.join(", ", required)
                            + " - run it from the shell.");
            return;
        }

        List<String> args = path.subList(1, path.size());
        terminal.writer().print(EXIT_SCREEN);
        terminal.writer().flush();
        terminal.setAttributes(cookedAttributes);

        try {
            int exitCode = commandRunner.run(args.toArray(String[]::new));
            terminal.writer().println();
            terminal.writer().println(
                    "Command finished with exit code " + exitCode + ". Press Enter to return...");
            terminal.writer().flush();
            int read;
            do {
                read = terminal.reader().read();
            } while (read >= 0 && read != '\n' && read != '\r');
            model.setStatusMessage("Last command: smartcity " + String.join(" ", args));
        } finally {
            terminal.enterRawMode();
            terminal.writer().print(ENTER_SCREEN);
            terminal.writer().flush();
        }
    }

    private static List<String> selectedPath(TuiModel model) {
        List<String> path = new ArrayList<>(model.path());
        if (model.selectedItem() != null) {
            path.add(model.selectedItem().name());
        }
        return path;
    }

    private static List<String> requiredArguments(CommandSpec spec) {
        List<String> required = new ArrayList<>();
        for (OptionSpec option : spec.options()) {
            if (option.required()) {
                required.add(option.longestName());
            }
        }
        for (PositionalParamSpec parameter : spec.positionalParameters()) {
            if (parameter.required()) {
                required.add(parameter.paramLabel());
            }
        }
        return required;
    }

    private static boolean isDumb(Terminal terminal) {
        String type = terminal.getType();
        return type == null || type.startsWith("dumb");
    }
}
