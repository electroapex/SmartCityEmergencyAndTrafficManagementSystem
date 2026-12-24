package com.smartcity.cli.commands.interactive;

import com.smartcity.cli.interactive.KeyStroke;

import java.util.List;
import java.util.Objects;
import java.util.function.Function;

/**
 * Dropdown-style field for predefined values.
 */
public final class ChoiceField<T> implements FormField {

    private final String key;
    private final String label;
    private final boolean required;
    private final List<T> options;
    private final Function<T, String> labeler;
    private String error;
    private int selectedIndex;

    public ChoiceField(
            String key,
            String label,
            boolean required,
            List<T> options,
            Function<T, String> labeler) {
        this(key, label, required, options, labeler, 0);
    }

    public ChoiceField(
            String key,
            String label,
            boolean required,
            List<T> options,
            Function<T, String> labeler,
            int initialIndex) {
        this.key = Objects.requireNonNull(key, "key");
        this.label = Objects.requireNonNull(label, "label");
        this.required = required;
        this.options = List.copyOf(Objects.requireNonNull(options, "options"));
        this.labeler = Objects.requireNonNull(labeler, "labeler");
        this.selectedIndex = this.options.isEmpty()
                ? -1
                : Math.max(0, Math.min(initialIndex, this.options.size() - 1));
    }

    @Override
    public String key() {
        return key;
    }

    @Override
    public String label() {
        return label;
    }

    @Override
    public boolean required() {
        return required;
    }

    @Override
    public String error() {
        return error;
    }

    @Override
    public void clearError() {
        error = null;
    }

    @Override
    public void validate() {
        if (required && options.isEmpty()) {
            error = "No options available";
        } else if (required && selectedIndex < 0) {
            error = "Required";
        } else {
            error = null;
        }
    }

    @Override
    public Object value() {
        return selectedIndex < 0 ? null : options.get(selectedIndex);
    }

    @Override
    public String displayValue(boolean focused) {
        if (options.isEmpty()) {
            return required ? "(no options)" : "(none)";
        }
        String selectedLabel = labeler.apply(options.get(selectedIndex));
        return focused ? "◀ " + selectedLabel + " ▶" : selectedLabel;
    }

    @Override
    public boolean isChoice() {
        return true;
    }

    @Override
    public void handleKey(KeyStroke key) {
        if (options.isEmpty()) {
            return;
        }
        switch (key.key()) {
            case LEFT, UP -> selectedIndex = Math.floorMod(selectedIndex - 1, options.size());
            case RIGHT, DOWN -> selectedIndex = Math.floorMod(selectedIndex + 1, options.size());
            default -> {
                // Other keys are handled by the form.
            }
        }
    }
}
