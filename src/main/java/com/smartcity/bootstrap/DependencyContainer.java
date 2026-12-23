package com.smartcity.bootstrap;

import com.smartcity.common.exceptions.DependencyResolutionException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.lang.reflect.Constructor;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Supplier;
import java.util.stream.Collectors;

/**
 * Small dependency container with two capabilities:
 *
 * <ul>
 *   <li>explicit singleton bindings, created lazily from a {@link Supplier};</li>
 *   <li>transient construction by constructor injection for unbound types.</li>
 * </ul>
 *
 * <p>This is deliberately not a framework: no classpath scanning, proxies or
 * lifecycle annotations. AutoCloseable singletons are closed in reverse
 * creation order.</p>
 */
public final class DependencyContainer implements AutoCloseable {

    private static final Logger LOG = LoggerFactory.getLogger(DependencyContainer.class);

    private final Map<Class<?>, Supplier<?>> bindings = new LinkedHashMap<>();
    private final Map<Class<?>, Object> singletons = new LinkedHashMap<>();
    private final List<AutoCloseable> closeables = new ArrayList<>();
    private boolean closed;

    public <T> void register(Class<T> type, Supplier<? extends T> supplier) {
        Objects.requireNonNull(type, "type");
        Objects.requireNonNull(supplier, "supplier");
        ensureOpen();
        if (bindings.containsKey(type) || singletons.containsKey(type)) {
            throw new IllegalStateException("A binding for " + type.getName() + " already exists");
        }
        bindings.put(type, supplier);
    }

    public <T> void registerSingleton(Class<T> type, T instance) {
        Objects.requireNonNull(type, "type");
        Objects.requireNonNull(instance, "instance");
        ensureOpen();
        if (bindings.containsKey(type) || singletons.containsKey(type)) {
            throw new IllegalStateException("A binding for " + type.getName() + " already exists");
        }
        singletons.put(type, instance);
        if (instance instanceof AutoCloseable closeable) {
            closeables.add(closeable);
        }
    }

    /**
     * Returns the singleton bound to {@code type}, creating it on first use.
     */
    public <T> T resolve(Class<T> type) {
        Objects.requireNonNull(type, "type");
        ensureOpen();

        Object existing = singletons.get(type);
        if (existing != null) {
            return type.cast(existing);
        }

        Supplier<?> supplier = bindings.get(type);
        if (supplier == null) {
            throw new DependencyResolutionException("No binding registered for " + type.getName());
        }

        Object created = supplier.get();
        if (created == null) {
            throw new DependencyResolutionException("Binding for " + type.getName() + " produced null");
        }
        singletons.put(type, created);
        if (created instanceof AutoCloseable closeable) {
            closeables.add(closeable);
        }
        return type.cast(created);
    }

    /**
     * Creates a transient instance, resolving constructor parameters from
     * existing singletons or recursively constructing them.
     */
    public <T> T create(Class<T> type) {
        Objects.requireNonNull(type, "type");
        ensureOpen();
        return create(type, new LinkedHashSet<>());
    }

    private <T> T create(Class<T> type, Set<Class<?>> resolutionPath) {
        if (!resolutionPath.add(type)) {
            String path = resolutionPath.stream()
                    .map(Class::getName)
                    .collect(Collectors.joining(" -> "));
            throw new DependencyResolutionException(
                    "Circular dependency detected: " + path + " -> " + type.getName());
        }
        try {
            Object existing = singletons.get(type);
            if (existing != null) {
                return type.cast(existing);
            }
            if (bindings.containsKey(type)) {
                return resolve(type);
            }

            Constructor<T> constructor = selectConstructor(type);
            Class<?>[] parameterTypes = constructor.getParameterTypes();
            Object[] arguments = new Object[parameterTypes.length];
            for (int index = 0; index < parameterTypes.length; index++) {
                arguments[index] = create(parameterTypes[index], resolutionPath);
            }
            makeAccessible(constructor, type);
            return constructor.newInstance(arguments);
        } catch (InvocationTargetException exception) {
            Throwable cause = exception.getCause() == null ? exception : exception.getCause();
            throw new DependencyResolutionException(
                    "Constructor of " + type.getName() + " failed: " + cause.getMessage(), cause);
        } catch (ReflectiveOperationException | SecurityException exception) {
            throw new DependencyResolutionException(
                    "Unable to instantiate " + type.getName() + ": " + exception.getMessage(), exception);
        } finally {
            resolutionPath.remove(type);
        }
    }

    @SuppressWarnings("unchecked")
    private static <T> Constructor<T> selectConstructor(Class<T> type) {
        if (type.isInterface() || Modifier.isAbstract(type.getModifiers())) {
            throw new DependencyResolutionException("Cannot instantiate abstract type " + type.getName());
        }

        List<Constructor<?>> candidates = Arrays.stream(type.getDeclaredConstructors())
                .filter(constructor -> !constructor.isSynthetic())
                .toList();
        if (candidates.isEmpty()) {
            throw new DependencyResolutionException("No constructor found for " + type.getName());
        }
        if (candidates.size() == 1) {
            return (Constructor<T>) candidates.get(0);
        }

        List<Constructor<?>> publicCandidates = candidates.stream()
                .filter(constructor -> Modifier.isPublic(constructor.getModifiers()))
                .toList();
        if (publicCandidates.size() == 1) {
            return (Constructor<T>) publicCandidates.get(0);
        }
        throw new DependencyResolutionException(
                "Class " + type.getName()
                        + " has multiple constructors; keep exactly one public constructor or register a binding");
    }

    private static <T> void makeAccessible(Constructor<T> constructor, Class<T> type) {
        if (!Modifier.isPublic(constructor.getModifiers()) || !Modifier.isPublic(type.getModifiers())) {
            constructor.setAccessible(true);
        }
    }

    private void ensureOpen() {
        if (closed) {
            throw new IllegalStateException("The dependency container is closed");
        }
    }

    @Override
    public void close() {
        if (closed) {
            return;
        }
        closed = true;
        for (int index = closeables.size() - 1; index >= 0; index--) {
            AutoCloseable closeable = closeables.get(index);
            try {
                closeable.close();
            } catch (Exception exception) {
                LOG.warn("Failed to close {}", closeable.getClass().getName(), exception);
            }
        }
        closeables.clear();
        singletons.clear();
        bindings.clear();
    }
}
