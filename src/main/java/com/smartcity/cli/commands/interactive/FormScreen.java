package com.smartcity.cli.commands.interactive;

import com.smartcity.cli.interactive.KeyStroke;
import com.smartcity.common.exceptions.SmartCityException;
import com.smartcity.cli.formatters.TuiTheme;
import com.smartcity.common.utilities.TextWidth;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Function;
import java.util.function.Supplier;

/**
 * Keyboard-driven form with validated fields plus Submit/Cancel buttons.
 */
public final class FormScreen implements TuiScreen {

    private final String title;
    private final List<FormField> fields;
    private final Function<FormScreen, ScreenResult> onSubmit;
    private final Supplier<ScreenResult> onCancel;
    private final TuiTheme theme;

    private int focusIndex;
    private String status = "";

    public FormScreen(
            String title,
            List<FormField> fields,
            Function<FormScreen, ScreenResult> onSubmit,
            Supplier<ScreenResult> onCancel,
            TuiTheme theme) {
        this.title = Objects.requireNonNull(title, "title");
        this.fields = List.copyOf(Objects.requireNonNull(fields, "fields"));
        this.onSubmit = Objects.requireNonNull(onSubmit, "onSubmit");
        this.onCancel = Objects.requireNonNull(onCancel, "onCancel");
        this.theme = Objects.requireNonNull(theme, "theme");
    }

    @Override
    public String title() {
        return title;
    }

    @Override
    public List<String> body(int width, int height) {
        List<String> lines = new ArrayList<>();
        int labelWidth = fields.stream()
                .mapToInt(field -> field.label().length())
                .max()
                .orElse(0);

        for (int index = 0; index < fields.size(); index++) {
            FormField field = fields.get(index);
            boolean focused = focusIndex == index;
            String marker = focused ? "› " : "  ";
            String prefix = marker + TextWidth.padRight(field.label(), labelWidth) + ": ";
            String[] valueLines = field.displayValue(focused).split("\n", -1);
            int visibleLines = Math.min(valueLines.length, 5);
            for (int lineIndex = 0; lineIndex < visibleLines; lineIndex++) {
                String line = lineIndex == 0
                        ? prefix + valueLines[0]
                        : " ".repeat(prefix.length()) + valueLines[lineIndex];
                lines.add(focused ? theme.highlight(line) : theme.secondary(line));
            }
            if (valueLines.length > visibleLines) {
                lines.add(theme.dim(" ".repeat(prefix.length()) + "… "
                        + (valueLines.length - visibleLines) + " more line(s)"));
            }
            if (field.error() != null) {
                lines.add("    " + theme.errorBadge("✖ " + field.error()));
            }
        }

        lines.add("");
        lines.add(theme.dim("  ─────────────────────────────────────────────────"));
        lines.add("  " + renderButton("Submit", focusIndex == fields.size())
                + "    " + renderButton("Cancel", focusIndex == fields.size() + 1));
        return lines;
    }

    private String renderButton(String label, boolean selected) {
        String button = "[ " + label + " ]";
        return selected ? theme.selected(button) : theme.dim(button);
    }

    @Override
    public ScreenResult handle(KeyStroke key) {
        int totalFocusables = fields.size() + 2;
        switch (key.key()) {
            case TAB -> focusIndex = (focusIndex + 1) % totalFocusables;
            case SHIFT_TAB -> focusIndex = Math.floorMod(focusIndex - 1, totalFocusables);
            case ESCAPE -> {
                return onCancel.get();
            }
            case ENTER -> {
                FormField current = focusedField();
                if (current != null && current.isMultiline()) {
                    current.handleKey(key);
                } else if (current != null && current.isChoice()) {
                    focusIndex = nextFieldIndex();
                } else if (focusIndex == fields.size()) {
                    return submit();
                } else if (focusIndex == fields.size() + 1) {
                    return onCancel.get();
                } else {
                    focusIndex = nextFieldIndex();
                }
            }
            case UP -> focusIndex = Math.max(0, focusIndex - 1);
            case DOWN -> focusIndex = Math.min(totalFocusables - 1, focusIndex + 1);
            case LEFT, RIGHT -> {
                if (focusedField() != null) {
                    focusedField().handleKey(key);
                } else if (focusIndex == fields.size()) {
                    focusIndex = fields.size() + 1;
                } else if (focusIndex == fields.size() + 1) {
                    focusIndex = fields.size();
                }
            }
            case CHARACTER, BACKSPACE, HOME, END -> {
                if (focusedField() != null) {
                    focusedField().handleKey(key);
                }
            }
            default -> {
                // Ignore other keys.
            }
        }
        return ScreenResult.none();
    }

    private ScreenResult submit() {
        for (FormField field : fields) {
            field.clearError();
            field.validate();
        }
        for (int index = 0; index < fields.size(); index++) {
            if (fields.get(index).error() != null) {
                focusIndex = index;
                status = "Please fix the highlighted fields.";
                return ScreenResult.none();
            }
        }
        try {
            return onSubmit.apply(this);
        } catch (SmartCityException | IllegalArgumentException exception) {
            status = exception.getMessage() == null
                    ? exception.getClass().getSimpleName()
                    : exception.getMessage();
            return ScreenResult.none();
        }
    }

    private int nextFieldIndex() {
        for (int index = focusIndex + 1; index < fields.size(); index++) {
            FormField field = fields.get(index);
            if (!field.required() && !"".equals(String.valueOf(field.value()))
                    && field.value() != null) {
                continue;
            }
            return index;
        }
        return fields.size();
    }

    private FormField focusedField() {
        return focusIndex < fields.size() ? fields.get(focusIndex) : null;
    }

    public Map<String, Object> values() {
        Map<String, Object> values = new LinkedHashMap<>();
        for (FormField field : fields) {
            values.put(field.key(), field.value());
        }
        return values;
    }

    public String text(String key) {
        Object value = requireValue(key);
        return value == null ? "" : value.toString();
    }

    public int integer(String key) {
        return Integer.parseInt(text(key).trim());
    }

    @SuppressWarnings("unchecked")
    public <T> T choice(String key) {
        return (T) requireValue(key);
    }

    private Object requireValue(String key) {
        return fields.stream()
                .filter(field -> field.key().equals(key))
                .findFirst()
                .map(FormField::value)
                .orElseThrow(() -> new IllegalArgumentException("Unknown form field: " + key));
    }

    @Override
    public String footerHints() {
        return "Tab/Shift+Tab fields  ↑/↓ move  ←/→ edit  Enter next/newline/submit  Esc cancel";
    }

    @Override
    public String statusMessage() {
        return status;
    }
}
