package com.minecopilot.provider;

import com.minecopilot.util.Json;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Formatacao de mensagens e parsing de respostas compatíveis com OpenAI. */
class OpenAiFormatTest {

    @Test
    void requestBodyContainsMessagesAndTools() {
        ChatRequest request = new ChatRequest("gpt-test",
                List.of(ChatMessage.system("seja util"), ChatMessage.user("oi")),
                0.5, 256,
                List.of(new ToolDefinition("player_status", "estado", "{\"type\":\"object\",\"properties\":{}}")));

        var body = com.minecopilot.provider.openai.OpenAiFormat.requestBody(request);

        assertEquals("gpt-test", body.get("model").getAsString());
        assertEquals(0.5, body.get("temperature").getAsDouble(), 0.0001);
        assertEquals(256, body.get("max_tokens").getAsInt());
        assertEquals(2, body.getAsJsonArray("messages").size());
        assertEquals(1, body.getAsJsonArray("tools").size());
        assertEquals("system", body.getAsJsonArray("messages").get(0).getAsJsonObject()
                .get("role").getAsString());
    }

    @Test
    void assistantToolCallsAreSerialized() {
        ChatMessage assistant = ChatMessage.assistantWithToolCalls("", List.of(
                new ToolCallSpec("call_1", "player_status", "{}")));
        ChatRequest request = new ChatRequest("m", List.of(assistant), 0.7, 128, List.of());

        var body = com.minecopilot.provider.openai.OpenAiFormat.requestBody(request);
        var message = body.getAsJsonArray("messages").get(0).getAsJsonObject();

        var call = message.getAsJsonArray("tool_calls").get(0).getAsJsonObject();
        assertEquals("call_1", call.get("id").getAsString());
        assertEquals("player_status", call.getAsJsonObject("function").get("name").getAsString());
        assertFalse(body.has("tools"));
    }

    @Test
    void parsesToolCallResponse() {
        String json = """
                {"model":"m","choices":[{"finish_reason":"tool_calls","message":{
                  "content":null,
                  "tool_calls":[{"id":"c1","type":"function","function":{"name":"search_items",
                    "arguments":{"consulta":"ferro"}}}]}}],
                 "usage":{"prompt_tokens":10,"completion_tokens":5}}
                """;
        var parsed = com.minecopilot.provider.openai.OpenAiFormat.parseResponse(Json.parseObject(json));

        assertEquals(1, parsed.toolCalls().size());
        assertEquals("search_items", parsed.toolCalls().get(0).name());
        assertEquals(10, parsed.usage().inputTokens());
        assertEquals(5, parsed.usage().outputTokens());
        assertEquals("m", parsed.model());
    }

    @Test
    void parsesPlainText() {
        String json = "{\"choices\":[{\"message\":{\"content\":\"ola mundo\"}}]}";
        var parsed = com.minecopilot.provider.openai.OpenAiFormat.parseResponse(Json.parseObject(json));
        assertEquals("ola mundo", parsed.content());
        assertTrue(parsed.toolCalls().isEmpty());
        assertEquals(TokenUsage.EMPTY, parsed.usage());
    }

    @Test
    void masksApiKeys() {
        assertEquals("", ProviderSettings.mask(""));
        assertEquals("****", ProviderSettings.mask("curta"));
        assertEquals("sk-…abcd", ProviderSettings.mask("sk-1234567890abcd"));
    }

    @Test
    void registryKnowsBuiltInProviders() {
        assertTrue(com.minecopilot.provider.ProviderRegistry.all().containsKey("cosmospro"));
        assertTrue(com.minecopilot.provider.ProviderRegistry.all().containsKey("openai"));
        assertTrue(com.minecopilot.provider.ProviderRegistry.all().containsKey("gemini"));
        assertTrue(com.minecopilot.provider.ProviderRegistry.all().containsKey("anthropic"));
    }

    @Test
    void providerSettingsNormalizeInvalidValues() {
        ProviderSettings settings = new ProviderSettings(null, null, null, null, -3, -1, -1, false);
        assertEquals("", settings.providerId());
        assertEquals(0, settings.temperature(), 0.0001);
        assertEquals(1024, settings.maxTokens());
        assertEquals(60, settings.timeoutSeconds());
        assertFalse(settings.hasApiKey());
    }

    @Test
    void unavailableProviderFailsFastWithoutKey() {
        var provider = com.minecopilot.provider.ProviderRegistry.create(
                new ProviderSettings("openai", "https://example.invalid/v1", "", "m", 0.7, 100, 10, true),
                new com.minecopilot.provider.http.HttpTransport());
        var error = provider.chat(new ChatRequest("m", List.of(ChatMessage.user("oi")), 0.7, 100, List.of()))
                .handle((r, e) -> e).join();
        assertTrue(error != null && error.getMessage().toLowerCase().contains("api key"));
    }

    @Test
    void emptyEndpointFallsBackToProviderDefault() {
        var provider = com.minecopilot.provider.ProviderRegistry.create(
                new ProviderSettings("openai", "", "sk-x", "m", 0.7, 100, 10, true),
                new com.minecopilot.provider.http.HttpTransport());
        assertEquals("openai", provider.id());
        assertEquals("OpenAI", provider.displayName());
    }

    @Test
    void jsonHelpersMapDefaults() {
        var object = Json.object();
        object.addProperty("nome", "cobalto");
        assertEquals("cobalto", Json.str(object, "nome", "x"));
        assertEquals("padrao", Json.str(object, "ausente", "padrao"));
        assertEquals(7, Json.integer(object, "ausente", 7));
        assertEquals(Map.of(), Map.of());
    }
}
