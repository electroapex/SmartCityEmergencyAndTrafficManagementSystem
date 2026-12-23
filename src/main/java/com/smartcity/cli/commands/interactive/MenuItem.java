package com.smartcity.cli.commands.interactive;

import com.smartcity.common.utilities.DomainValidation;

import java.util.Objects;
import java.util.function.Supplier;

/**
 * One selectable row in a {@link MenuScreen}.
 */
public record MenuItem(String label, String description, Supplier<ScreenResult> action) {

    public MenuItem {
        label = DomainValidation.requireText(label, "label");
        description = description == null ? "" : description;
        action = Objects.requireNonNull(action, "action");
    }

    public static MenuItem of(String label, String description, Supplier<ScreenResult> action) {
        return new MenuItem(label, description, action);
    }
}
