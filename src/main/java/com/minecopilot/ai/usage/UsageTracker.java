package com.minecopilot.ai.usage;

import com.minecopilot.provider.TokenUsage;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Historico de consumo em memoria, com agregados por dia/provedor/modelo.
 *
 * <p>Persistido pelo orquestrador em arquivo JSON para sobreviver a reinicios.
 * Thread-safe sem locks (atomics + lista sincronizada).</p>
 */
public final class UsageTracker {
    private static final int MAX_ENTRIES = 5000;

    private final List<Entry> entries = new ArrayList<>();
    private final AtomicLong dayTokens = new AtomicLong();
    private volatile LocalDate currentDay = LocalDate.now();

    public synchronized void record(String providerId, String model, TokenUsage usage,
                                    double costUsd, boolean cached, Instant at) {
        rollDayIfNeeded();
        entries.add(new Entry(providerId, model, usage.inputTokens(), usage.outputTokens(),
                costUsd, cached, at));
        if (!cached) dayTokens.addAndGet(usage.total());
        while (entries.size() > MAX_ENTRIES) entries.remove(0);
    }

    private void rollDayIfNeeded() {
        LocalDate today = LocalDate.now();
        if (!today.equals(currentDay)) {
            currentDay = today;
            dayTokens.set(0);
        }
    }

    public int tokensToday() {
        rollDayIfNeeded();
        return (int) dayTokens.get();
    }

    public synchronized Snapshot snapshot() {
        int input = 0;
        int output = 0;
        double cost = 0;
        int requests = 0;
        int cachedRequests = 0;
        for (Entry e : entries) {
            requests++;
            input += e.inputTokens;
            output += e.outputTokens;
            cost += e.costUsd;
            if (e.cached) cachedRequests++;
        }
        return new Snapshot(requests, cachedRequests, input, output, cost, tokensToday());
    }

    public synchronized List<Entry> recent(int limit) {
        int from = Math.max(0, entries.size() - limit);
        return List.copyOf(entries.subList(from, entries.size()));
    }

    public synchronized void load(List<Entry> loaded) {
        entries.clear();
        entries.addAll(loaded);
        while (entries.size() > MAX_ENTRIES) entries.remove(0);
    }

    public static LocalDate dayOf(Instant instant) {
        return instant.atZone(ZoneId.systemDefault()).toLocalDate();
    }

    public record Entry(String providerId, String model, int inputTokens, int outputTokens,
                        double costUsd, boolean cached, Instant at) {}

    public record Snapshot(int requests, int cachedRequests, int inputTokens, int outputTokens,
                           double costUsd, int tokensToday) {}
}
