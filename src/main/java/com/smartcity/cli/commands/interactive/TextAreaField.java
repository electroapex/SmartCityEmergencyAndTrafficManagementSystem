package com.smartcity.cli.commands.interactive;

import com.smartcity.cli.interactive.KeyStroke;
import com.smartcity.cli.interactive.TerminalKey;

import java.util.Objects;
import java.util.function.Function;

/**
 * Editable multi-line text component for form screens.
 *
 * <p>Enter inserts a newline while the field is focused; Tab, Shift+Tab and
 * the Up/Down arrows move between fields and buttons.</p>
 */
public final class TextAreaField implements FormField {

    public static final int DEFAULT_MAX_LENGTH = 2000;

    private final String key;
    private final String label;
    private final boolean required;
    private final Function<String, String> validator;
    private final int maxLength;
    private final StringBuilder value;
    private String error;
    private int cursor;

    public TextAreaField(
            String key,
            String label,
            boolean required,
            String initialValue,
            int maxLength,
            Function<String, String> validator) {
        this.key = Objects.requireNonNull(key, "key");
        this.label = Objects.requireNonNull(label, "label");
        this.required = required;
        if (maxLength <= 0) {
            throw new IllegalArgumentException("maxLength must be positive");
        }
        this.maxLength = maxLength;
        this.validator = validator;
        String initial = initialValue == null ? "" : initialValue;
        this.value = new StringBuilder(initial.length() <= maxLength ? initial : initial.substring(0, maxLength));
        this.cursor = this.value.length();
    }

    public static TextAreaField optional(String key, String label) {
        return new TextAreaField(key, label, false, "", DEFAULT_MAX_LENGTH, null);
    }

    public static TextAreaField optional(
            String key, String label, Function<String, String> validator) {
        return new TextAreaField(key, label, false, "", DEFAULT_MAX_LENGTH, validator);
    }

    public static TextAreaField required(String key, String label) {
        return new TextAreaField(key, label, true, "", DEFAULT_MAX_LENGTH, null);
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
        String text = value.toString();
        if (required && text.trim().isEmpty()) {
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
    public boolean isMultiline() {
        return true;
    }

    @Override
    public void handleKey(KeyStroke key) {
        switch (key.key()) {
            case CHARACTER -> {
                if (!Character.isISOControl(key.character()) && value.length() < maxLength) {
                    value.insert(cursor, key.character());
                    cursor++;
                }
            }
            case ENTER -> {
                if (value.length() < maxLength) {
                    value.insert(cursor, '\n');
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

    public int lineCount() {
        if (value.length() == 0) {
            return 1;
        }
        int lines = 1;
        for (int index = 0; index < value.length(); index++) {
            if (value.charAt(index) == '\n') {
                lines++;
            }
        }
        return lines;
    }
}
