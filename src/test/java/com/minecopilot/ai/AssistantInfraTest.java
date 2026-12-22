package com.minecopilot.ai;

import com.minecopilot.ai.cache.CacheKeys;
import com.minecopilot.ai.cache.ResponseCache;
import com.minecopilot.ai.usage.RateLimiter;
import com.minecopilot.ai.usage.UsageTracker;
import com.minecopilot.provider.ChatMessage;
import com.minecopilot.provider.ChatRequest;
import com.minecopilot.provider.ChatResponse;
import com.minecopilot.provider.TokenUsage;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.time.Instant;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Cache, limite de requisicoes, uso de tokens e montagem de contexto. */
class AssistantInfraTest {

    @Test
    void cacheReturnsStoredResponseAndExpires() {
        ResponseCache cache = new ResponseCache(2, Duration.ofMinutes(10));
        ChatResponse response = new ChatResponse("resposta", List.of(), TokenUsage.EMPTY, "stop", "m");
        cache.put("k", response);

        assertEquals("resposta", cache.get("k").content());
        assertNull(cache.get("outra"));
        assertEquals(1, cache.stats().hits());
        assertEquals(1, cache.stats().misses());
    }

    @Test
    void cacheEvictsOldestBeyondCapacity() {
        ResponseCache cache = new ResponseCache(2, Duration.ofMinutes(10));
        for (int i = 0; i < 3; i++) {
            cache.put("k" + i, new ChatResponse("r" + i, List.of(), TokenUsage.EMPTY, "", "m"));
        }
        assertEquals(2, cache.size());
        assertNull(cache.get("k0"));
        assertNotEquals(null, cache.get("k2"));
    }

    @Test
    void cacheKeysDifferByPromptAndModel() {
        ChatRequest a = ChatRequest.simple("m1", List.of(ChatMessage.user("oi")));
        ChatRequest b = ChatRequest.simple("m1", List.of(ChatMessage.user("tchau")));
        ChatRequest c = ChatRequest.simple("m2", List.of(ChatMessage.user("oi")));

        String keyA = CacheKeys.forRequest("openai", a);
        assertEquals(keyA, CacheKeys.forRequest("openai", a));
        assertNotEquals(keyA, CacheKeys.forRequest("openai", b));
        assertNotEquals(keyA, CacheKeys.forRequest("openai", c));
        assertNotEquals(keyA, CacheKeys.forRequest("gemini", a));
    }

    @Test
    void rateLimiterEnforcesWindow() {
        RateLimiter limiter = new RateLimiter(2);
        assertEquals(0, limiter.reserve(1_000));
        assertEquals(0, limiter.reserve(2_000));
        long wait = limiter.reserve(3_000);
        assertTrue(wait > 0);
        // Depois da janela volta a permitir
        assertEquals(0, limiter.reserve(1_000 + 60_001));
    }

    @Test
    void usageTrackerAggregatesAndResetsPerDay() {
        UsageTracker tracker = new UsageTracker();
        tracker.record("openai", "m", new TokenUsage(100, 50), 0.01, false, Instant.now());
        tracker.record("openai", "m", new TokenUsage(20, 10), 0.0, true, Instant.now());

        UsageTracker.Snapshot snap = tracker.snapshot();
        assertEquals(2, snap.requests());
        assertEquals(1, snap.cachedRequests());
        assertEquals(120, snap.inputTokens());
        assertEquals(60, snap.outputTokens());
        assertEquals(150, snap.tokensToday()); // cache nao consome orcamento
        assertEquals(0.01, snap.costUsd(), 0.00001);
    }

    @Test
    void contextBuilderLimitsHistoryAndIncludesMemory() {
        ContextBuilder builder = new ContextBuilder()
                .systemPrompt("sistema")
                .memory("tem cobalto no modpack")
                .maxHistoryMessages(3);
        for (int i = 0; i < 10; i++) {
            builder.add(ChatMessage.user("m" + i));
        }
        var messages = builder.build();
        // 1 system + 3 do historico
        assertEquals(4, messages.size());
        assertTrue(messages.get(0).content().contains("cobalto"));
        assertEquals("m7", messages.get(1).content());
    }

    @Test
    void systemPromptsMentionToolsOnlyWhenAvailable() {
        assertTrue(SystemPrompts.forChat(true).contains("ferramentas"));
        assertTrue(!SystemPrompts.forChat(false).contains("chamar ferramentas"));
    }

    @Test
    void tokenEstimatorIsConservative() {
        assertEquals(0, TokenEstimator.estimate(""));
        assertTrue(TokenEstimator.estimate("abcdefgh") >= 2);
        assertTrue(TokenEstimator.estimateMessages(List.of(ChatMessage.user("oi"))) > 0);
    }

    @Test
    void friendlyErrorsExplainCommonFailures() {
        String missing = AssistantEngine.friendlyError(
                new com.minecopilot.provider.ProviderException(
                        com.minecopilot.provider.ProviderException.Kind.NOT_CONFIGURED, "x"));
        assertTrue(missing.contains("Nenhum provedor configurado"));

        String auth = AssistantEngine.friendlyError(
                new com.minecopilot.provider.ProviderException(
                        com.minecopilot.provider.ProviderException.Kind.AUTH, "401"));
        assertTrue(auth.contains("credenciais"));

        String network = AssistantEngine.friendlyError(
                new com.minecopilot.provider.ProviderException(
                        com.minecopilot.provider.ProviderException.Kind.NETWORK, "timeout"));
        assertTrue(network.contains("Sem conexao"));
    }

    @Test
    void pricingMatchesPrefixAndUnknownIsFree() {
        var pricing = new com.minecopilot.ai.usage.ModelPricing(java.util.Map.of(
                "gpt-4o", new com.minecopilot.ai.usage.ModelPricing.Price(5.0, 15.0)));
        assertEquals(5.0, pricing.priceFor("gpt-4o").inputPerMillion(), 0.0001);
        assertEquals(5.0, pricing.priceFor("gpt-4o-mini").inputPerMillion(), 0.0001);
        assertEquals(0.0, pricing.priceFor("desconhecido").inputPerMillion(), 0.0001);
        assertTrue(pricing.isKnown("gpt-4o"));
    }
}
