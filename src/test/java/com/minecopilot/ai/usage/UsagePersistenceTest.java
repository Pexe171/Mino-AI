package com.minecopilot.ai.usage;

import com.minecopilot.provider.TokenUsage;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Gravacao e leitura do historico de consumo sem perder dados nem expor segredos. */
class UsagePersistenceTest {

    @Test
    void savesAndLoadsEntries(@TempDir Path dir) throws Exception {
        UsageTracker tracker = new UsageTracker();
        tracker.record("openai", "gpt-4o-mini", new TokenUsage(100, 40), 0.002, false, Instant.now());
        tracker.record("gemini", "gemini-2.0-flash", new TokenUsage(10, 5), 0.0, true, Instant.now());
        Path file = dir.resolve("usage.json");

        UsagePersistence.save(tracker, file);
        assertTrue(Files.exists(file));

        List<UsageTracker.Entry> loaded = UsagePersistence.load(file);
        assertEquals(2, loaded.size());
        assertEquals("openai", loaded.get(0).providerId());
        assertEquals(100, loaded.get(0).inputTokens());
        assertEquals(40, loaded.get(0).outputTokens());
        assertEquals(0.002, loaded.get(0).costUsd(), 0.000001);
        assertFalse(loaded.get(0).cached());
        assertTrue(loaded.get(1).cached());

        UsageTracker restored = new UsageTracker();
        restored.load(loaded);
        assertEquals(2, restored.snapshot().requests());
    }

    @Test
    void missingFileLoadsEmpty(@TempDir Path dir) {
        assertTrue(UsagePersistence.load(dir.resolve("nao-existe.json")).isEmpty());
    }

    @Test
    void corruptedFileDoesNotThrow(@TempDir Path dir) throws Exception {
        Path file = dir.resolve("usage.json");
        Files.writeString(file, "{ isso nao e json");
        assertTrue(UsagePersistence.load(file).isEmpty());
    }

    @Test
    void savedFileContainsNoSecrets(@TempDir Path dir) throws Exception {
        UsageTracker tracker = new UsageTracker();
        tracker.record("openai", "gpt-4o", new TokenUsage(1, 1), 0.0, false, Instant.now());
        Path file = dir.resolve("usage.json");
        UsagePersistence.save(tracker, file);

        String content = Files.readString(file);
        assertFalse(content.toLowerCase().contains("apikey"));
        assertFalse(content.contains("sk-"));
        assertTrue(content.contains("openai"));
    }
}
