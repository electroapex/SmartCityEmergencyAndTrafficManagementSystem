package com.smartcity.persistence.repositories;

import java.util.List;
import java.util.Optional;

/**
 * Type-safe persistence contract for one aggregate.
 *
 * @param <T> entity type
 * @param <ID> identifier type
 */
public interface Repository<T, ID> {

    /**
     * Inserts a new entity. Fails if its identifier already exists.
     */
    T save(T entity);

    Optional<T> findById(ID id);

    List<T> findAll();

    /**
     * Replaces an existing entity. Fails if it does not exist.
     */
    T update(T entity);

    boolean deleteById(ID id);

    boolean existsById(ID id);

    long count();
}
