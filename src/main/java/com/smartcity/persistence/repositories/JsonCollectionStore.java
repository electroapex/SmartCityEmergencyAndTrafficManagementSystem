package com.smartcity.persistence.repositories;

import com.smartcity.common.exceptions.DataAccessException;
import com.smartcity.common.exceptions.DuplicateEntityException;
import com.smartcity.common.exceptions.EntityNotFoundException;
import com.smartcity.common.utilities.DomainValidation;
import com.smartcity.persistence.json.JsonFileStore;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;
import java.util.function.Predicate;

/**
 * JSON-backed collection with unique-ID enforcement and read-before-write
 * semantics. Every mutation loads and validates the current file before
 * replacing it atomically through {@link JsonFileStore}.
 */
final class JsonCollectionStore<T> {

    private final JsonFileStore fileStore;
    private final Path file;
    private final Class<T> elementType;
    private final Function<T, String> idExtractor;

    JsonCollectionStore(
            JsonFileStore fileStore,
            Path file,
            Class<T> elementType,
            Function<T, String> idExtractor) {
        this.fileStore = Objects.requireNonNull(fileStore, "fileStore");
        this.file = Objects.requireNonNull(file, "file").toAbsolutePath().normalize();
        this.elementType = Objects.requireNonNull(elementType, "elementType");
        this.idExtractor = Objects.requireNonNull(idExtractor, "idExtractor");
    }

    List<T> findAll() {
        List<T> entities = fileStore.readList(file, elementType);
        ensureUniqueIds(entities);
        return List.copyOf(entities);
    }

    Optional<T> findById(String id) {
        Objects.requireNonNull(id, "id");
        return findAll().stream()
                .filter(entity -> id.equals(idOf(entity)))
                .findFirst();
    }

    T save(T entity) {
        Objects.requireNonNull(entity, "entity");
        String id = idOf(entity);
        List<T> entities = new ArrayList<>(findAll());
        if (entities.stream().anyMatch(existing -> id.equals(idOf(existing)))) {
            throw new DuplicateEntityException(
                    "A " + elementType.getSimpleName() + " with id '" + id
                            + "' already exists in " + file.getFileName());
        }
        entities.add(entity);
        fileStore.writeList(file, entities);
        return entity;
    }

    T update(T entity) {
        Objects.requireNonNull(entity, "entity");
        String id = idOf(entity);
        List<T> entities = new ArrayList<>(findAll());
        int index = indexOf(entities, id);
        if (index < 0) {
            throw new EntityNotFoundException(
                    "No " + elementType.getSimpleName() + " with id '" + id
                            + "' exists in " + file.getFileName());
        }
        entities.set(index, entity);
        fileStore.writeList(file, entities);
        return entity;
    }

    boolean deleteById(String id) {
        Objects.requireNonNull(id, "id");
        List<T> entities = new ArrayList<>(findAll());
        boolean removed = entities.removeIf(existing -> id.equals(idOf(existing)));
        if (removed) {
            fileStore.writeList(file, entities);
        }
        return removed;
    }

    boolean existsById(String id) {
        return findById(id).isPresent();
    }

    long count() {
        return findAll().size();
    }

    List<T> findAllMatching(Predicate<T> predicate) {
        Objects.requireNonNull(predicate, "predicate");
        return findAll().stream().filter(predicate).toList();
    }

    void replaceAll(List<T> entities) {
        List<T> copy = List.copyOf(Objects.requireNonNull(entities, "entities"));
        ensureUniqueIds(copy);
        fileStore.writeList(file, copy);
    }

    private String idOf(T entity) {
        String id = idExtractor.apply(Objects.requireNonNull(entity, "entity"));
        return DomainValidation.requireIdentifier(id, "id");
    }

    private void ensureUniqueIds(List<T> entities) {
        Set<String> ids = new HashSet<>();
        for (T entity : entities) {
            String id = idOf(entity);
            if (!ids.add(id)) {
                throw new DataAccessException("Duplicate id '" + id + "' in " + file);
            }
        }
    }

    private int indexOf(List<T> entities, String id) {
        for (int index = 0; index < entities.size(); index++) {
            if (id.equals(idOf(entities.get(index)))) {
                return index;
            }
        }
        return -1;
    }
}
