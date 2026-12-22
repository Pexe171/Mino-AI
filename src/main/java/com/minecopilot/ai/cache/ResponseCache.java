package com.minecopilot.ai.cache;

import com.minecopilot.provider.ChatResponse;

import java.time.Duration;
import java.time.Instant;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Cache LRU de respostas de IA com expiracao por tempo (TTL).
 *
 * <p>A chave deve incluir provedor, modelo, temperatura e o conteudo completo
 * das mensagens; assim uma mudanca de configuracao invalida naturalmente as
 * entradas antigas.</p>
 */
public final class ResponseCache {
    private record Entry(ChatResponse response, Instant expiresAt) {}

    private final int maxEntries;
    private final Duration ttl;
    private final LinkedHashMap<String, Entry> entries = new LinkedHashMap<>(16, 0.75f, true);
    private long hits;
    private long misses;

    public ResponseCache(int maxEntries, Duration ttl) {
        this.maxEntries = Math.max(1, maxEntries);
        this.ttl = ttl;
    }

    public synchronized ChatResponse get(String key) {
        Entry entry = entries.get(key);
        if (entry == null) {
            misses++;
            return null;
        }
        if (entry.expiresAt().isBefore(Instant.now())) {
            entries.remove(key);
            misses++;
            return null;
        }
        hits++;
        return entry.response();
    }

    public synchronized void put(String key, ChatResponse response) {
        entries.put(key, new Entry(response, Instant.now().plus(ttl)));
        Iterator<Map.Entry<String, Entry>> it = entries.entrySet().iterator();
        while (entries.size() > maxEntries && it.hasNext()) {
            it.next();
            it.remove();
        }
    }

    public synchronized void clear() {
        entries.clear();
    }

    public synchronized int size() {
        return entries.size();
    }

    public synchronized Stats stats() {
        return new Stats(hits, misses, entries.size());
    }

    /** Remove apenas entradas expiradas, para chamar periodicamente. */
    public synchronized int purgeExpired() {
        Instant now = Instant.now();
        int removed = 0;
        Iterator<Map.Entry<String, Entry>> it = entries.entrySet().iterator();
        while (it.hasNext()) {
            if (it.next().getValue().expiresAt().isBefore(now)) {
                it.remove();
                removed++;
            }
        }
        return removed;
    }

    public record Stats(long hits, long misses, int size) {
        public double hitRate() {
            long total = hits + misses;
            return total == 0 ? 0 : hits / (double) total;
        }
    }
}
