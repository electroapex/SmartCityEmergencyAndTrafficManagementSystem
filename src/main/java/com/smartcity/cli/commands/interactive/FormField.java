package com.smartcity.cli.commands.interactive;

import com.smartcity.cli.interactive.KeyStroke;

/**
 * One editable row in a {@link FormScreen}.
 */
public interface FormField {

    String key();

    String label();

    boolean required();

    String error();

    void clearError();

    void validate();

    Object value();

    String displayValue(boolean focused);

    boolean isChoice();

    /** Multi-line fields consume Enter to insert a newline instead of advancing. */
    default boolean isMultiline() {
        return false;
    }

    void handleKey(KeyStroke key);
}
