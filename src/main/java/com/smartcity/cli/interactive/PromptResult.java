package com.smartcity.cli.interactive;

import java.util.Objects;
import java.util.Optional;

/**
 * Outcome of an interactive prompt.
 *
 * <p>{@link Outcome#BACK} and {@link Outcome#CANCELLED} exist so multi-step
 * wizards can navigate to the previous screen or abort without exceptions.</p>
 */
public record PromptResult(Outcome outcome, String value) {

    public enum Outcome {
        VALUE,
        BACK,
        CANCELLED
    }

    public PromptResult {
        Objects.requireNonNull(outcome, "outcome");
        if (outcome == Outcome.VALUE) {
            Objects.requireNonNull(value, "value");
        }
    }

    public static PromptResult value(String value) {
        return new PromptResult(Outcome.VALUE, value);
    }

    public static PromptResult back() {
        return new PromptResult(Outcome.BACK, null);
    }

    public static PromptResult cancelled() {
        return new PromptResult(Outcome.CANCELLED, null);
    }

    public boolean hasValue() {
        return outcome == Outcome.VALUE;
    }

    public Optional<String> selectedValue() {
        return Optional.ofNullable(value);
    }
}
