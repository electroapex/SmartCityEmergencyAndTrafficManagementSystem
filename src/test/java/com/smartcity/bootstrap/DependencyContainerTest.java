package com.smartcity.bootstrap;

import com.smartcity.common.exceptions.DependencyResolutionException;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class DependencyContainerTest {

    @Test
    void createsAndCachesBoundSingletons() {
        try (DependencyContainer container = new DependencyContainer()) {
            int[] calls = {0};
            container.register(Service.class, () -> {
                calls[0]++;
                return new Service("bound");
            });

            Service first = container.resolve(Service.class);
            Service second = container.resolve(Service.class);

            assertSame(first, second);
            assertEquals(1, calls[0]);
        }
    }

    @Test
    void injectsConstructorDependenciesTransiently() {
        try (DependencyContainer container = new DependencyContainer()) {
            container.registerSingleton(Service.class, new Service("singleton"));

            Consumer first = container.create(Consumer.class);
            Consumer second = container.create(Consumer.class);

            assertNotSame(first, second);
            assertSame(first.service(), second.service());
            assertEquals("singleton", first.service().name());
        }
    }

    @Test
    void detectsCircularConstructorDependencies() {
        try (DependencyContainer container = new DependencyContainer()) {
            DependencyResolutionException exception = assertThrows(
                    DependencyResolutionException.class, () -> container.create(Left.class));
            assertTrue(exception.getMessage().contains("Circular dependency"));
        }
    }

    @Test
    void closesAutoCloseableSingletonsInReverseOrder() {
        List<String> closed = new ArrayList<>();
        DependencyContainer container = new DependencyContainer();
        container.registerSingleton(Resource.class, new Resource("first", closed));
        container.registerSingleton(OtherResource.class, new OtherResource("second", closed));

        container.close();

        assertEquals(List.of("second", "first"), closed);
    }

    @Test
    void rejectsDuplicateBindings() {
        try (DependencyContainer container = new DependencyContainer()) {
            container.registerSingleton(Service.class, new Service("one"));
            assertThrows(IllegalStateException.class,
                    () -> container.register(Service.class, () -> new Service("two")));
        }
    }

    @Test
    void reportsMissingBindingsClearly() {
        try (DependencyContainer container = new DependencyContainer()) {
            DependencyResolutionException exception = assertThrows(
                    DependencyResolutionException.class, () -> container.resolve(Service.class));
            assertTrue(exception.getMessage().contains(Service.class.getName()));
        }
    }

    static final class Service {
        private final String name;

        Service(String name) {
            this.name = name;
        }

        String name() {
            return name;
        }
    }

    static final class Consumer {
        private final Service service;

        Consumer(Service service) {
            this.service = service;
        }

        Service service() {
            return service;
        }
    }

    static final class Left {
        Left(Right right) {
        }
    }

    static final class Right {
        Right(Left left) {
        }
    }

    static final class Resource implements AutoCloseable {
        private final String name;
        private final List<String> closed;

        Resource(String name, List<String> closed) {
            this.name = name;
            this.closed = closed;
        }

        @Override
        public void close() {
            closed.add(name);
        }
    }

    static final class OtherResource implements AutoCloseable {
        private final String name;
        private final List<String> closed;

        OtherResource(String name, List<String> closed) {
            this.name = name;
            this.closed = closed;
        }

        @Override
        public void close() {
            closed.add(name);
        }
    }
}
