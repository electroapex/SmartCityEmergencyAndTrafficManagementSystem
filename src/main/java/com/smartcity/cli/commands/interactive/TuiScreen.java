package com.smartcity.cli.commands.interactive;

import com.smartcity.cli.interactive.KeyStroke;

import java.util.List;

/**
 * One screen in the interactive console. Screens render their body only; the
 * surrounding frame, breadcrumb and status/footer lines are owned by
 * {@link TuiFrameRenderer}.
 */
public interface TuiScreen {

    String title();

    /**
     * Renders the body. {@code width} and {@code height} are the usable inner
     * dimensions, already excluding the frame.
     */
    List<String> body(int width, int height);

    ScreenResult handle(KeyStroke key);

    default String footerHints() {
        return "↑/↓ move  →/Enter select  ←/Esc back";
    }

    default String statusMessage() {
        return "";
    }
}
