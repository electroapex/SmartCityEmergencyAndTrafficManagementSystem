package com.smartcity.cli.commands.interactive;

import com.smartcity.cli.interactive.KeyStroke;
import com.smartcity.cli.interactive.TerminalKey;

import java.util.Objects;
import java.util.function.Function;

/**
 * Editable single-line text field with optional domain validation.
 */
public final class TextField implements FormField {

    private final String key;
    private final String label;
    private final boolean required;
    private final Function<String, String> validator;
    private final StringBuilder value;
    private String error;
    private int cursor;

    public TextField(
            String key,
            String label,
            boolean required,
            String initialValue,
            Function<String, String> validator) {
        this.key = Objects.requireNonNull(key, "key");
        this.label = Objects.requireNonNull(label, "label");
        this.required = required;
        this.validator = validator;
        this.value = new StringBuilder(initialValue == null ? "" : initialValue);
        this.cursor = this.value.length();
    }

    public static TextField required(String key, String label) {
        return new TextField(key, label, true, "", null);
    }

    public static TextField required(
            String key, String label, Function<String, String> validator) {
        return new TextField(key, label, true, "", validator);
    }

    public static TextField optional(
            String key, String label, Function<String, String> validator) {
        return new TextField(key, label, false, "", validator);
    }

    public static TextField optional(String key, String label) {
        return new TextField(key, label, false, "", null);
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
        String text = value.toString().trim();
        if (required && text.isEmpty()) {
            error = "Required";
            return;
        }
        if (validator != null && (!text.isEmpty() || required)) {
            error = validator.apply(text);
        } else {
            error = null;
        }
    }

    @Override
    public Object value() {
        return value.toString();
    }

    @Override
    public String displayValue(boolean focused) {
        String text = value.toString();
        if (!focused) {
            return text.isEmpty() ? "(empty)" : text;
        }
        int caret = Math.min(cursor, text.length());
        return text.substring(0, caret) + "▏" + text.substring(caret);
    }

    @Override
    public boolean isChoice() {
        return false;
    }

    @Override
    public void handleKey(KeyStroke key) {
        switch (key.key()) {
            case CHARACTER -> {
                if (!Character.isISOControl(key.character())) {
                    value.insert(cursor, key.character());
                    cursor++;
                }
            }
            case BACKSPACE -> {
                if (cursor > 0) {
                    value.deleteCharAt(cursor - 1);
                    cursor--;
                }
            }
            case LEFT -> cursor = Math.max(0, cursor - 1);
            case RIGHT -> cursor = Math.min(value.length(), cursor + 1);
            case HOME -> cursor = 0;
            case END -> cursor = value.length();
            default -> {
                // Other keys are handled by the form.
            }
        }
    }
}
