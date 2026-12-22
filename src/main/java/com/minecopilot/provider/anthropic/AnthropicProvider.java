package com.minecopilot.provider.anthropic;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.minecopilot.provider.AiProvider;
import com.minecopilot.provider.ChatMessage;
import com.minecopilot.provider.ChatRequest;
import com.minecopilot.provider.ChatResponse;
import com.minecopilot.provider.ChatRole;
import com.minecopilot.provider.ProviderException;
import com.minecopilot.provider.ProviderHealth;
import com.minecopilot.provider.ProviderSettings;
import com.minecopilot.provider.TokenUsage;
import com.minecopilot.provider.ToolCallSpec;
import com.minecopilot.provider.ToolDefinition;
import com.minecopilot.provider.http.HttpTransport;
import com.minecopilot.provider.openai.ProviderExecutors;
import com.minecopilot.provider.openai.ProviderRuntimeException;
import com.minecopilot.util.Json;

import java.net.http.HttpResponse;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;

/**
 * Provedor Anthropic Claude (Messages API).
 *
 * <p>System prompts vao em {@code system}; resultados de ferramenta viram
 * blocos {@code tool_result} dentro de mensagens de usuario, como exige a API.</p>
 */
public final class AnthropicProvider implements AiProvider {
    public static final String ID = "anthropic";
    private static final String DEFAULT_ENDPOINT = "https://api.anthropic.com/v1";
    private static final String API_VERSION = "2023-06-01";

    private final ProviderSettings settings;
    private final HttpTransport transport;

    public AnthropicProvider(ProviderSettings settings, HttpTransport transport) {
        this.settings = settings;
        this.transport = transport;
    }

    @Override
    public String id() {
        return ID;
    }

    @Override
    public String displayName() {
        return "Anthropic Claude";
    }

    private String baseUrl() {
        String endpoint = settings.hasEndpoint() ? settings.endpoint() : DEFAULT_ENDPOINT;
        while (endpoint.endsWith("/")) endpoint = endpoint.substring(0, endpoint.length() - 1);
        return endpoint;
    }

    private Map<String, String> headers() {
        return Map.of(
                "x-api-key", settings.apiKey(),
                "anthropic-version", API_VERSION);
    }

    @Override
    public CompletableFuture<ChatResponse> chat(ChatRequest request) {
        if (!settings.hasApiKey()) {
            return CompletableFuture.failedFuture(new ProviderException(
                    ProviderException.Kind.NOT_CONFIGURED, "API Key nao configurada para Anthropic Claude"));
        }
        return CompletableFuture.supplyAsync(() -> chatBlocking(request), ProviderExecutors.io());
    }

    private ChatResponse chatBlocking(ChatRequest request) {
        String model = request.model().isBlank() ? "claude-sonnet-4-5" : request.model();
        String body = Json.toJson(requestBody(request, model));
        try {
            HttpResponse<String> response = transport.postJson(baseUrl() + "/messages", headers(), body,
                    settings.timeoutSeconds());
            HttpTransport.checkStatus(response.statusCode(), response.body());
            return parseResponse(Json.parseObject(response.body()), model);
        } catch (ProviderException e) {
            throw new ProviderRuntimeException(e);
        } catch (RuntimeException e) {
            throw new ProviderRuntimeException(new ProviderException(
                    ProviderException.Kind.INVALID_RESPONSE, "Resposta invalida da Anthropic: " + e.getMessage(), e));
        }
    }

    static JsonObject requestBody(ChatRequest request, String model) {
        JsonObject body = new JsonObject();
        body.addProperty("model", model);
        body.addProperty("max_tokens", request.maxTokens());
        body.addProperty("temperature", request.temperature());

        List<String> system = new ArrayList<>();
        JsonArray messages = new JsonArray();

        for (ChatMessage message : request.messages()) {
            if (message.role() == ChatRole.SYSTEM) {
                system.add(message.content());
                continue;
            }
            if (message.role() == ChatRole.TOOL) {
                JsonObject toolResult = new JsonObject();
                toolResult.addProperty("type", "tool_result");
                toolResult.addProperty("tool_use_id", message.toolCallId() == null ? "" : message.toolCallId());
                toolResult.addProperty("content", message.content());
                JsonObject entry = new JsonObject();
                entry.addProperty("role", "user");
                JsonArray content = new JsonArray();
                content.add(toolResult);
                entry.add("content", content);
                messages.add(entry);
                continue;
            }
            JsonObject entry = new JsonObject();
            entry.addProperty("role", message.role() == ChatRole.ASSISTANT ? "assistant" : "user");
            JsonArray content = new JsonArray();
            if (!message.content().isEmpty()) {
                JsonObject text = new JsonObject();
                text.addProperty("type", "text");
                text.addProperty("text", message.content());
                content.add(text);
            }
            for (ToolCallSpec call : message.toolCalls()) {
                JsonObject use = new JsonObject();
                use.addProperty("type", "tool_use");
                use.addProperty("id", call.id());
                use.addProperty("name", call.name());
                use.add("input", Json.parse(call.argumentsJson()));
                content.add(use);
            }
            if (content.isEmpty()) {
                JsonObject text = new JsonObject();
                text.addProperty("type", "text");
                text.addProperty("text", "(vazio)");
                content.add(text);
            }
            entry.add("content", content);
            messages.add(entry);
        }

        body.add("messages", messages);
        if (!system.isEmpty()) body.addProperty("system", String.join("\n\n", system));

        if (!request.tools().isEmpty()) {
            JsonArray tools = new JsonArray();
            for (ToolDefinition tool : request.tools()) {
                JsonObject t = new JsonObject();
                t.addProperty("name", tool.name());
                t.addProperty("description", tool.description());
                t.add("input_schema", Json.parse(tool.parameters()));
                tools.add(t);
            }
            body.add("tools", tools);
        }
        return body;
    }

    static ChatResponse parseResponse(JsonObject root, String model) {
        StringBuilder text = new StringBuilder();
        List<ToolCallSpec> calls = new ArrayList<>();
        if (root.has("content")) {
            for (JsonElement element : root.getAsJsonArray("content")) {
                JsonObject block = element.getAsJsonObject();
                String type = Json.str(block, "type", "");
                if ("text".equals(type)) {
                    text.append(Json.str(block, "text", ""));
                } else if ("tool_use".equals(type)) {
                    calls.add(new ToolCallSpec(
                            Json.str(block, "id", "toolu_" + calls.size()),
                            Json.str(block, "name", ""),
                            block.has("input") ? Json.toJson(block.get("input")) : "{}"));
                }
            }
        }
        TokenUsage usage = TokenUsage.EMPTY;
        if (root.has("usage")) {
            JsonObject u = root.getAsJsonObject("usage");
            usage = new TokenUsage(Json.integer(u, "input_tokens", 0), Json.integer(u, "output_tokens", 0));
        }
        String finish = Json.str(root, "stop_reason", "");
        return new ChatResponse(text.toString(), calls, usage, finish, model);
    }

    @Override
    public CompletableFuture<List<String>> listModels() {
        if (!settings.hasApiKey()) return CompletableFuture.completedFuture(List.of());
        return CompletableFuture.supplyAsync(() -> {
            try {
                HttpResponse<String> response = transport.get(baseUrl() + "/models", headers(),
                        settings.timeoutSeconds());
                HttpTransport.checkStatus(response.statusCode(), response.body());
                JsonObject root = Json.parseObject(response.body());
                List<String> models = new ArrayList<>();
                if (root.has("data")) {
                    for (JsonElement element : root.getAsJsonArray("data")) {
                        JsonObject model = element.getAsJsonObject();
                        models.add(Json.str(model, "id", ""));
                    }
                }
                models.removeIf(String::isBlank);
                models.sort(String::compareTo);
                return models;
            } catch (ProviderException e) {
                throw new ProviderRuntimeException(e);
            }
        }, ProviderExecutors.io());
    }

    @Override
    public CompletableFuture<ProviderHealth> checkHealth() {
        if (!settings.hasApiKey()) {
            return CompletableFuture.completedFuture(ProviderHealth.fail("API Key nao configurada"));
        }
        return listModels().handle((models, error) -> {
            if (error != null) {
                Throwable cause = error.getCause() == null ? error : error.getCause();
                return ProviderHealth.fail("Falha na conexao: " + cause.getMessage());
            }
            return ProviderHealth.ok("Conexao OK (" + models.size() + " modelos)", models);
        });
    }
}
