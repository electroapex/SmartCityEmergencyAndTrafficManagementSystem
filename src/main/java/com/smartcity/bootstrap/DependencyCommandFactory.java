package com.smartcity.bootstrap;

import picocli.CommandLine.IFactory;

import java.util.Objects;

/**
 * Bridges Picocli command instantiation to the application's dependency
 * container, enabling constructor injection in command classes.
 */
final class DependencyCommandFactory implements IFactory {

    private final DependencyContainer container;

    DependencyCommandFactory(DependencyContainer container) {
        this.container = Objects.requireNonNull(container, "container");
    }

    @Override
    public <K> K create(Class<K> cls) {
        return container.create(cls);
    }
}
