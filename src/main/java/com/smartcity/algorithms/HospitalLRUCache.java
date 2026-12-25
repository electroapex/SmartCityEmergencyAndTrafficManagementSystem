package com.smartcity.algorithms;

import com.smartcity.domain.models.CacheStatistics;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

/**
 * Hand-built Least Recently Used (LRU) cache combining a custom separate-chaining
 * hash table with a custom doubly linked list.
 *
 * <p>No {@code java.util.HashMap} or {@code java.util.LinkedHashMap} is used.
 * The hash table provides average {@code O(1)} key-to-node lookup with collision
 * chaining and dynamic resizing (load factor {@code 0.75}). The doubly linked
 * list maintains exact access recency: {@code head} is the most recently used
 * (MRU) entry and {@code tail} is the least recently used (LRU) entry.</p>
 *
 * <p>Average time complexity:
 * <ul>
 *   <li>{@link #get(Object)}: {@code O(1)}</li>
 *   <li>{@link #put(Object, Object)}: {@code O(1)} amortized</li>
 *   <li>{@link #remove(Object)}: {@code O(1)}</li>
 *   <li>{@link #contains(Object)}: {@code O(1)}</li>
 * </ul>
 * Space complexity: {@code O(capacity)}.</p>
 */
public final class HospitalLRUCache<K, V> {

    private static final int DEFAULT_BUCKETS = 16;
    private static final double MAX_LOAD_FACTOR = 0.75;

    /** Doubly linked list node storing one cached entry. */
    private static final class ListNode<K, V> {
        final K key;
        V value;
        ListNode<K, V> prev;
        ListNode<K, V> next;

        ListNode(K key, V value) {
            this.key = key;
            this.value = value;
        }
    }

    /** Separate-chaining hash bucket entry mapping a key to its list node. */
    private static final class BucketNode<K, V> {
        final K key;
        final ListNode<K, V> listNode;
        BucketNode<K, V> next;

        BucketNode(K key, ListNode<K, V> listNode, BucketNode<K, V> next) {
            this.key = key;
            this.listNode = listNode;
            this.next = next;
        }
    }

    /** Read-only snapshot of one cache entry in MRU-to-LRU order. */
    public record CacheEntry<K, V>(K key, V value) {
    }

    private int capacity;
    private int size;
    private long hits;
    private long misses;
    private long evictions;

    private ListNode<K, V> head; // Most recently used
    private ListNode<K, V> tail; // Least recently used
    private BucketNode<K, V>[] buckets;

    @SuppressWarnings("unchecked")
    public HospitalLRUCache(int capacity) {
        if (capacity <= 0) {
            throw new IllegalArgumentException("capacity must be positive");
        }
        this.capacity = capacity;
        this.buckets = new BucketNode[initialBucketCount(capacity)];
    }

    /**
     * Retrieves the value for {@code key} and promotes it to the MRU head.
     * Records a hit when present and a miss when absent.
     */
    public Optional<V> get(K key) {
        Objects.requireNonNull(key, "key");
        ListNode<K, V> node = findNode(key);
        if (node == null) {
            misses++;
            return Optional.empty();
        }
        hits++;
        moveToHead(node);
        return Optional.of(node.value);
    }

    /**
     * Inserts or updates {@code key} and moves it to the MRU head.
     * Evicts the LRU tail entry when capacity would be exceeded.
     */
    public void put(K key, V value) {
        Objects.requireNonNull(key, "key");
        Objects.requireNonNull(value, "value");
        ListNode<K, V> existing = findNode(key);
        if (existing != null) {
            existing.value = value;
            moveToHead(existing);
            return;
        }
        if (size >= capacity) {
            evictTail();
        }
        ListNode<K, V> node = new ListNode<>(key, value);
        insertAtHead(node);
        putInMap(key, node);
        size++;
        maybeResize();
    }

    /**
     * Removes {@code key} if present and returns its previous value.
     */
    public Optional<V> remove(K key) {
        Objects.requireNonNull(key, "key");
        ListNode<K, V> node = removeFromMap(key);
        if (node == null) {
            return Optional.empty();
        }
        unlink(node);
        size--;
        return Optional.of(node.value);
    }

    /**
     * Returns {@code true} if {@code key} is currently cached without changing
     * recency order or hit/miss statistics.
     */
    public boolean contains(K key) {
        Objects.requireNonNull(key, "key");
        return findNode(key) != null;
    }

    /**
     * Removes all entries from the cache and resets size to zero.
     */
    @SuppressWarnings("unchecked")
    public void clear() {
        head = null;
        tail = null;
        size = 0;
        buckets = new BucketNode[initialBucketCount(capacity)];
    }

    public int size() {
        return size;
    }

    public boolean isEmpty() {
        return size == 0;
    }

    public int capacity() {
        return capacity;
    }

    /**
     * Updates maximum capacity, evicting LRU tail entries if needed.
     */
    public void setCapacity(int newCapacity) {
        if (newCapacity <= 0) {
            throw new IllegalArgumentException("capacity must be positive");
        }
        this.capacity = newCapacity;
        while (size > capacity) {
            evictTail();
        }
    }

    public CacheStatistics statistics() {
        return new CacheStatistics(capacity, size, hits, misses, evictions);
    }

    public void resetStatistics() {
        hits = 0L;
        misses = 0L;
        evictions = 0L;
    }

    /**
     * Returns all cached entries ordered from MRU ({@code head}) to LRU ({@code tail}).
     */
    public List<CacheEntry<K, V>> entriesMostRecentFirst() {
        List<CacheEntry<K, V>> entries = new ArrayList<>(size);
        ListNode<K, V> current = head;
        while (current != null) {
            entries.add(new CacheEntry<>(current.key, current.value));
            current = current.next;
        }
        return entries;
    }

    /**
     * Returns keys ordered from MRU ({@code head}) to LRU ({@code tail}).
     */
    public List<K> keysMostRecentFirst() {
        List<K> keys = new ArrayList<>(size);
        ListNode<K, V> current = head;
        while (current != null) {
            keys.add(current.key);
            current = current.next;
        }
        return keys;
    }

    /**
     * Verifies internal list/hash consistency (useful for tests).
     */
    public boolean verifyInvariants() {
        int forward = 0;
        ListNode<K, V> current = head;
        ListNode<K, V> prev = null;
        while (current != null) {
            if (current.prev != prev) {
                return false;
            }
            if (findNode(current.key) != current) {
                return false;
            }
            prev = current;
            current = current.next;
            forward++;
        }
        if (prev != tail || forward != size) {
            return false;
        }
        int mapCount = 0;
        for (BucketNode<K, V> bucket : buckets) {
            BucketNode<K, V> entry = bucket;
            while (entry != null) {
                mapCount++;
                entry = entry.next;
            }
        }
        return mapCount == size;
    }

    private void evictTail() {
        if (tail == null) {
            return;
        }
        ListNode<K, V> evicted = tail;
        unlink(evicted);
        removeFromMap(evicted.key);
        size--;
        evictions++;
    }

    private void insertAtHead(ListNode<K, V> node) {
        node.prev = null;
        node.next = head;
        if (head != null) {
            head.prev = node;
        }
        head = node;
        if (tail == null) {
            tail = node;
        }
    }

    private void moveToHead(ListNode<K, V> node) {
        if (node == head) {
            return;
        }
        unlink(node);
        insertAtHead(node);
    }

    private void unlink(ListNode<K, V> node) {
        if (node.prev != null) {
            node.prev.next = node.next;
        } else {
            head = node.next;
        }
        if (node.next != null) {
            node.next.prev = node.prev;
        } else {
            tail = node.prev;
        }
        node.prev = null;
        node.next = null;
    }

    private ListNode<K, V> findNode(K key) {
        int index = bucketIndex(key, buckets.length);
        BucketNode<K, V> current = buckets[index];
        while (current != null) {
            if (current.key.equals(key)) {
                return current.listNode;
            }
            current = current.next;
        }
        return null;
    }

    private void putInMap(K key, ListNode<K, V> listNode) {
        int index = bucketIndex(key, buckets.length);
        buckets[index] = new BucketNode<>(key, listNode, buckets[index]);
    }

    private ListNode<K, V> removeFromMap(K key) {
        int index = bucketIndex(key, buckets.length);
        BucketNode<K, V> current = buckets[index];
        BucketNode<K, V> prev = null;
        while (current != null) {
            if (current.key.equals(key)) {
                if (prev == null) {
                    buckets[index] = current.next;
                } else {
                    prev.next = current.next;
                }
                return current.listNode;
            }
            prev = current;
            current = current.next;
        }
        return null;
    }

    @SuppressWarnings("unchecked")
    private void maybeResize() {
        if ((double) size / buckets.length <= MAX_LOAD_FACTOR) {
            return;
        }
        int newLength = buckets.length * 2;
        BucketNode<K, V>[] newBuckets = new BucketNode[newLength];
        for (BucketNode<K, V> bucket : buckets) {
            BucketNode<K, V> current = bucket;
            while (current != null) {
                BucketNode<K, V> next = current.next;
                int index = bucketIndex(current.key, newLength);
                current.next = newBuckets[index];
                newBuckets[index] = current;
                current = next;
            }
        }
        buckets = newBuckets;
    }

    private static int bucketIndex(Object key, int length) {
        int h = key.hashCode();
        h ^= (h >>> 16);
        return h & (length - 1);
    }

    private static int initialBucketCount(int capacity) {
        int target = Math.max(DEFAULT_BUCKETS, (int) Math.ceil(capacity / MAX_LOAD_FACTOR));
        int power = 1;
        while (power < target) {
            power <<= 1;
        }
        return power;
    }
}
