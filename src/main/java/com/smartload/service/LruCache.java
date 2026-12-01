package com.smartload.service;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;

/**
 * Small bounded in-memory cache that evicts the least recently used entry.
 * A size of zero turns caching off.
 */
class LruCache<K, V> {

    private final Map<K, V> entries;
    private final int maxSize;

    LruCache(int maxSize) {
        this.maxSize = maxSize;
        this.entries = new LinkedHashMap<>(16, 0.75f, true) {
            @Override
            protected boolean removeEldestEntry(Map.Entry<K, V> eldest) {
                return size() > LruCache.this.maxSize;
            }
        };
    }

    synchronized Optional<V> get(K key) {
        return maxSize == 0 ? Optional.empty() : Optional.ofNullable(entries.get(key));
    }

    synchronized void put(K key, V value) {
        if (maxSize > 0) {
            entries.put(key, value);
        }
    }

    synchronized int size() {
        return entries.size();
    }
}
