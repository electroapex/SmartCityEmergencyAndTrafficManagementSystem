package com.smartcity.cli.commands.interactive;

import com.smartcity.common.utilities.AnsiStyle;
import com.smartcity.common.utilities.TextWidth;
import org.junit.jupiter.api.Test;
import picocli.CommandLine;
import picocli.CommandLine.Command;
import picocli.CommandLine.Model.CommandSpec;
import picocli.CommandLine.Option;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class TuiRendererTest {

    private static final int WIDTH = 100;
    private static final int HEIGHT = 30;

    private final TuiRenderer renderer = new TuiRenderer(new AnsiStyle(false));

    @Test
    void rendersABorderedLayoutWithExactWidth() {
        CommandSpec root = rootSpec();
        String frame = renderer.render(new TuiModel(CommandTree.from(root)), root, WIDTH, HEIGHT);

        List<String> lines = frame.lines().toList();
        assertEquals(HEIGHT, lines.size());
        for (String line : lines) {
            assertEquals(WIDTH, TextWidth.visibleLength(line), () -> "wrong width: " + line);
        }
        assertTrue(frame.contains("SmartCity Command Center"));
        assertTrue(frame.contains("smartcity"));
        assertTrue(frame.contains("Commands"));
        assertTrue(frame.contains("Details"));
    }

    @Test
    void showsSelectedCommandDetailsAndExamples() {
        CommandSpec root = rootSpec();
        TuiModel model = new TuiModel(CommandTree.from(root));

        String groupFrame = renderer.render(model, root, WIDTH, HEIGHT);
        assertTrue(groupFrame.contains("Usage: smartcity group"));

        model.enter();
        String leafFrame = renderer.render(model, root, WIDTH, HEIGHT);
        assertTrue(leafFrame.contains("Usage: smartcity group leaf"));
        assertTrue(leafFrame.contains("--name"));
        assertTrue(leafFrame.contains("Examples:"));
    }

    @Test
    void helpOverlayShowsKeyBindings() {
        CommandSpec root = rootSpec();
        TuiModel model = new TuiModel(CommandTree.from(root));
        model.toggleHelp();

        String frame = renderer.render(model, root, WIDTH, HEIGHT);

        assertTrue(frame.contains("SmartCity Command Center - keys"));
        assertTrue(frame.contains("move selection"));
        assertTrue(frame.contains("quit"));
    }

    @Test
    void tooSmallTerminalReportsTheRequirement() {
        CommandSpec root = rootSpec();
        String frame = renderer.render(new TuiModel(CommandTree.from(root)), root, 40, 10);

        assertTrue(frame.contains("Terminal too small"));
        assertTrue(frame.contains("80x20"));
    }

    private static CommandSpec rootSpec() {
        return new CommandLine(new TestRoot()).getCommandSpec();
    }

    @Command(name = "smartcity", description = "Test root", subcommands = TestGroup.class)
    static final class TestRoot {
    }

    @Command(name = "group", description = "A test group", subcommands = TestLeaf.class)
    static final class TestGroup {
    }

    @Command(
            name = "leaf",
            description = "A test leaf",
            footer = {"Examples:", "  smartcity group leaf --name demo"})
    static final class TestLeaf {
        @Option(names = "--name", description = "A name")
        String name;
    }
}
