package com.smartcity.cli.commands.interactive;

import java.util.Objects;

/**
 * Navigation outcome returned by a screen.
 */
public sealed interface ScreenResult {

    record None() implements ScreenResult {
    }

    record Push(TuiScreen screen) implements ScreenResult {
    }

    record Pop() implements ScreenResult {
    }

    record Replace(TuiScreen screen) implements ScreenResult {
    }

    record Exit() implements ScreenResult {
    }

    static ScreenResult none() {
        return new None();
    }

    static ScreenResult push(TuiScreen screen) {
        return new Push(Objects.requireNonNull(screen, "screen"));
    }

    static ScreenResult pop() {
        return new Pop();
    }

    static ScreenResult replace(TuiScreen screen) {
        return new Replace(Objects.requireNonNull(screen, "screen"));
    }

    static ScreenResult exit() {
        return new Exit();
    }
}
