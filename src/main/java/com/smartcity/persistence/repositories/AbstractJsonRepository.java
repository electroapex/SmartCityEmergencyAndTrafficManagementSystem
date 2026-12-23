package com.smartcity.persistence.repositories;

import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Predicate;

/**
 * Delegates the generic repository contract to a {@link JsonCollectionStore}.
 * Concrete repositories add entity-specific queries.
 */
public abstract class AbstractJsonRepository<T> implements Repository<T, String> {

    private final JsonCollectionStore<T> store;

    protected AbstractJsonRepository(JsonCollectionStore<T> store) {
        this.store = Objects.requireNonNull(store, "store");
    }

    @Override
    public T save(T entity) {
        return store.save(entity);
    }

    @Override
    public Optional<T> findById(String id) {
        return store.findById(id);
    }

    @Override
    public List<T> findAll() {
        return store.findAll();
    }

    @Override
    public T update(T entity) {
        return store.update(entity);
    }

    @Override
    public boolean deleteById(String id) {
        return store.deleteById(id);
    }

    @Override
    public boolean existsById(String id) {
        return store.existsById(id);
    }

    @Override
    public long count() {
        return store.count();
    }

    protected List<T> findAllMatching(Predicate<T> predicate) {
        return store.findAllMatching(predicate);
    }

    protected void replaceAll(List<T> entities) {
        store.replaceAll(entities);
    }
}
