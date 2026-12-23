package com.minecopilot.provider.anthropic;

import com.minecopilot.provider.ChatMessage;
import com.minecopilot.provider.ChatRequest;
import com.minecopilot.provider.TokenUsage;
import com.minecopilot.provider.ToolCallSpec;
import com.minecopilot.provider.ToolDefinition;
import com.minecopilot.util.Json;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Traducao entre o formato interno e a Messages API (Anthropic / Cosmos Pro). */
class AnthropicFormatTest {

    @Test
    void systemPromptsGoToSystemField() {
        ChatRequest request = new ChatRequest("claude-x",
                List.of(ChatMessage.system("seja util"), ChatMessage.user("oi")),
                0.5, 256, List.of());

        var body = AnthropicProvider.requestBody(request, "claude-x");

        assertEquals("claude-x", body.get("model").getAsString());
        assertEquals("seja util", body.get("system").getAsString());
        assertEquals(256, body.get("max_tokens").getAsInt());
        var messages = body.getAsJsonArray("messages");
        assertEquals(1, messages.size());
        assertEquals("user", messages.get(0).getAsJsonObject().get("role").getAsString());
    }

    @Test
    void temperatureIsClampedToApiRange() {
        ChatRequest request = new ChatRequest("m", List.of(ChatMessage.user("oi")), 2.0, 64, List.of());
        assertEquals(1.0, AnthropicProvider.requestBody(request, "m").get("temperature").getAsDouble(), 0.0001);
    }

    @Test
    void toolDefinitionsUseInputSchema() {
        ChatRequest request = new ChatRequest("m", List.of(ChatMessage.user("oi")), 0.5, 64,
                List.of(new ToolDefinition("player_status", "estado",
                        "{\"type\":\"object\",\"properties\":{}}")));

        var tools = AnthropicProvider.requestBody(request, "m").getAsJsonArray("tools");

        assertEquals(1, tools.size());
        assertEquals("player_status", tools.get(0).getAsJsonObject().get("name").getAsString());
        assertTrue(tools.get(0).getAsJsonObject().has("input_schema"));
        assertFalse(tools.get(0).getAsJsonObject().has("function"));
    }

    @Test
    void assistantToolUseAndToolResultStayPaired() {
        ChatMessage assistant = ChatMessage.assistantWithToolCalls("", List.of(
                new ToolCallSpec("toolu_1", "player_status", "{\"x\":1}")));
        ChatMessage result = ChatMessage.toolResult("toolu_1", "player_status", "vida: 20");
        ChatRequest request = new ChatRequest("m", List.of(
                ChatMessage.user("como estou?"), assistant, result), 0.5, 64, List.of());

        var messages = AnthropicProvider.requestBody(request, "m").getAsJsonArray("messages");

        assertEquals(3, messages.size());
        var use = messages.get(1).getAsJsonObject().getAsJsonArray("content")
                .get(0).getAsJsonObject();
        assertEquals("tool_use", use.get("type").getAsString());
        assertEquals("toolu_1", use.get("id").getAsString());
        var block = messages.get(2).getAsJsonObject().getAsJsonArray("content")
                .get(0).getAsJsonObject();
        assertEquals("tool_result", block.get("type").getAsString());
        assertEquals("toolu_1", block.get("tool_use_id").getAsString());
    }

    @Test
    void consecutiveToolResultsAreGroupedInOneUserMessage() {
        ChatMessage assistant = ChatMessage.assistantWithToolCalls("", List.of(
                new ToolCallSpec("a", "t1", "{}"),
                new ToolCallSpec("b", "t2", "{}")));
        ChatRequest request = new ChatRequest("m", List.of(
                ChatMessage.user("faca"),
                assistant,
                ChatMessage.toolResult("a", "t1", "r1"),
                ChatMessage.toolResult("b", "t2", "r2")), 0.5, 64, List.of());

        var messages = AnthropicProvider.requestBody(request, "m").getAsJsonArray("messages");

        assertEquals(3, messages.size());
        var results = messages.get(2).getAsJsonObject().getAsJsonArray("content");
        assertEquals(2, results.size());
    }

    @Test
    void orphanToolUseIsDroppedAfterHistoryTruncation() {
        ChatMessage assistant = ChatMessage.assistantWithToolCalls("", List.of(
                new ToolCallSpec("perdido", "t1", "{}")));
        ChatRequest request = new ChatRequest("m", List.of(
                ChatMessage.user("faca"), assistant), 0.5, 64, List.of());

        var messages = AnthropicProvider.requestBody(request, "m").getAsJsonArray("messages");

        assertEquals(1, messages.size());
        assertEquals("user", messages.get(0).getAsJsonObject().get("role").getAsString());
    }

    @Test
    void parsesTextToolUseAndUsage() {
        String json = """
                {"model":"claude-x","stop_reason":"tool_use",
                 "content":[{"type":"text","text":"vou verificar"},
                            {"type":"tool_use","id":"toolu_9","name":"player_status","input":{"detalhe":true}}],
                 "usage":{"input_tokens":12,"output_tokens":7}}
                """;

        var parsed = AnthropicProvider.parseResponse(Json.parseObject(json), "claude-x");

        assertEquals("vou verificar", parsed.content());
        assertEquals(1, parsed.toolCalls().size());
        assertEquals("toolu_9", parsed.toolCalls().get(0).id());
        assertEquals("{\"detalhe\":true}", parsed.toolCalls().get(0).argumentsJson());
        assertEquals(new TokenUsage(12, 7), parsed.usage());
        assertEquals("tool_use", parsed.finishReason());
    }

    @Test
    void parsesPlainTextWithoutUsage() {
        var parsed = AnthropicProvider.parseResponse(
                Json.parseObject("{\"content\":[{\"type\":\"text\",\"text\":\"ola\"}]}"), "m");

        assertEquals("ola", parsed.content());
        assertTrue(parsed.toolCalls().isEmpty());
        assertEquals(TokenUsage.EMPTY, parsed.usage());
    }

    @Test
    void endpointAcceptsUrlWithOrWithoutVersion() {
        var transport = new com.minecopilot.provider.http.HttpTransport();
        assertEquals("https://br1-api.cosmospro.dev/v1", baseUrl(
                "https://br1-api.cosmospro.dev", transport));
        assertEquals("https://br1-api.cosmospro.dev/v1", baseUrl(
                "https://br1-api.cosmospro.dev/", transport));
        assertEquals("https://br1-api.cosmospro.dev/v1", baseUrl(
                "https://br1-api.cosmospro.dev/v1", transport));
        assertEquals("https://br1-api.cosmospro.dev/v1", baseUrl(
                "https://br1-api.cosmospro.dev/v1/", transport));
        assertEquals("http://localhost:11434/v1", baseUrl(
                "http://localhost:11434/v1", transport));
    }

    private static String baseUrl(String endpoint,
                                  com.minecopilot.provider.http.HttpTransport transport) {
        var settings = new com.minecopilot.provider.ProviderSettings(
                "anthropic", endpoint, "sk-x", "claude-sonnet-5-5", 0.7, 100, 10, true);
        return new AnthropicProvider(settings, transport).baseUrl();
    }
}
