package com.minecopilot.provider.gemini;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.minecopilot.provider.AiProvider;
import com.minecopilot.provider.ChatMessage;
import com.minecopilot.provider.ChatRequest;
import com.minecopilot.provider.ChatResponse;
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
 * Provedor Google Gemini (generateContent).
 *
 * <p>Traduz o formato interno para {@code contents}/{@code systemInstruction}/
 * {@code functionDeclarations} e de volta para {@link ChatResponse}.</p>
 */
public final class GeminiProvider implements AiProvider {
    public static final String ID = "gemini";
    private static final String DEFAULT_ENDPOINT = "https://generativelanguage.googleapis.com/v1beta";

    private final ProviderSettings settings;
    private final HttpTransport transport;

    public GeminiProvider(ProviderSettings settings, HttpTransport transport) {
        this.settings = settings;
        this.transport = transport;
    }

    @Override
    public String id() {
        return ID;
    }

    @Override
    public String displayName() {
        return "Google Gemini";
    }

    private String baseUrl() {
        String endpoint = settings.hasEndpoint() ? settings.endpoint() : DEFAULT_ENDPOINT;
        while (endpoint.endsWith("/")) endpoint = endpoint.substring(0, endpoint.length() - 1);
        return endpoint;
    }

    @Override
    public CompletableFuture<ChatResponse> chat(ChatRequest request) {
        if (!settings.hasApiKey()) {
            return CompletableFuture.failedFuture(new ProviderException(
                    ProviderException.Kind.NOT_CONFIGURED, "API Key nao configurada para Google Gemini"));
        }
        return CompletableFuture.supplyAsync(() -> chatBlocking(request), ProviderExecutors.io());
    }

    private ChatResponse chatBlocking(ChatRequest request) {
        String model = request.model().isBlank() ? "gemini-2.0-flash" : request.model();
        String url = baseUrl() + "/models/" + model + ":generateContent?key=" + settings.apiKey();
        JsonObject body = requestBody(request);
        try {
            HttpResponse<String> response = transport.postJson(url, Map.of(), Json.toJson(body),
                    settings.timeoutSeconds());
            HttpTransport.checkStatus(response.statusCode(), response.body());
            return parseResponse(Json.parseObject(response.body()), model);
        } catch (ProviderException e) {
            throw new ProviderRuntimeException(e);
        } catch (RuntimeException e) {
            throw new ProviderRuntimeException(new ProviderException(
                    ProviderException.Kind.INVALID_RESPONSE, "Resposta invalida do Gemini: " + e.getMessage(), e));
        }
    }

    static JsonObject requestBody(ChatRequest request) {
        JsonObject body = new JsonObject();
        JsonArray contents = new JsonArray();
        List<String> systemParts = new ArrayList<>();

        for (ChatMessage message : request.messages()) {
            if (message.role() == com.minecopilot.provider.ChatRole.SYSTEM) {
                systemParts.add(message.content());
                continue;
            }
            JsonObject entry = new JsonObject();
            entry.addProperty("role", message.role() == com.minecopilot.provider.ChatRole.ASSISTANT ? "model" : "user");
            JsonArray parts = new JsonArray();
            if (message.role() == com.minecopilot.provider.ChatRole.TOOL) {
                JsonObject fnResponse = new JsonObject();
                fnResponse.addProperty("name", message.toolName() == null ? "" : message.toolName());
                fnResponse.add("response", Json.parse(
                        message.content().isBlank() ? "{\"result\":\"\"}" : message.content()));
                JsonObject part = new JsonObject();
                part.add("functionResponse", fnResponse);
                parts.add(part);
            } else {
                if (!message.content().isEmpty()) {
                    JsonObject textPart = new JsonObject();
                    textPart.addProperty("text", message.content());
                    parts.add(textPart);
                }
                for (ToolCallSpec call : message.toolCalls()) {
                    JsonObject fnCall = new JsonObject();
                    fnCall.addProperty("name", call.name());
                    fnCall.add("args", Json.parse(call.argumentsJson()));
                    JsonObject part = new JsonObject();
                    part.add("functionCall", fnCall);
                    parts.add(part);
                }
            }
            entry.add("parts", parts);
            contents.add(entry);
        }

        body.add("contents", contents);

        if (!systemParts.isEmpty()) {
            JsonObject system = new JsonObject();
            JsonArray parts = new JsonArray();
            JsonObject text = new JsonObject();
            text.addProperty("text", String.join("\n\n", systemParts));
            parts.add(text);
            system.add("parts", parts);
            body.add("systemInstruction", system);
        }

        JsonObject generation = new JsonObject();
        generation.addProperty("temperature", request.temperature());
        generation.addProperty("maxOutputTokens", request.maxTokens());
        body.add("generationConfig", generation);

        if (!request.tools().isEmpty()) {
            JsonArray declarations = new JsonArray();
            for (ToolDefinition tool : request.tools()) {
                JsonObject declaration = new JsonObject();
                declaration.addProperty("name", tool.name());
                declaration.addProperty("description", tool.description());
                declaration.add("parameters", Json.parse(tool.parameters()));
                declarations.add(declaration);
            }
            JsonArray tools = new JsonArray();
            JsonObject wrapper = new JsonObject();
            wrapper.add("functionDeclarations", declarations);
            tools.add(wrapper);
            body.add("tools", tools);
        }
        return body;
    }

    static ChatResponse parseResponse(JsonObject root, String model) {
        StringBuilder text = new StringBuilder();
        List<ToolCallSpec> calls = new ArrayList<>();
        if (root.has("candidates")) {
            JsonArray candidates = root.getAsJsonArray("candidates");
            if (!candidates.isEmpty()) {
                JsonObject candidate = candidates.get(0).getAsJsonObject();
                JsonObject content = candidate.has("content") ? candidate.getAsJsonObject("content") : new JsonObject();
                if (content.has("parts")) {
                    for (JsonElement element : content.getAsJsonArray("parts")) {
                        JsonObject part = element.getAsJsonObject();
                        if (part.has("text")) text.append(part.get("text").getAsString());
                        if (part.has("functionCall")) {
                            JsonObject fn = part.getAsJsonObject("functionCall");
                            calls.add(new ToolCallSpec(
                                    "gemini_" + calls.size(),
                                    Json.str(fn, "name", ""),
                                    fn.has("args") ? Json.toJson(fn.get("args")) : "{}"));
                        }
                    }
                }
            }
        }
        TokenUsage usage = TokenUsage.EMPTY;
        if (root.has("usageMetadata")) {
            JsonObject meta = root.getAsJsonObject("usageMetadata");
            usage = new TokenUsage(Json.integer(meta, "promptTokenCount", 0),
                    Json.integer(meta, "candidatesTokenCount", 0));
        }
        String finish = "";
        if (root.has("candidates") && !root.getAsJsonArray("candidates").isEmpty()) {
            finish = Json.str(root.getAsJsonArray("candidates").get(0).getAsJsonObject(), "finishReason", "");
        }
        return new ChatResponse(text.toString(), calls, usage, finish, model);
    }

    @Override
    public CompletableFuture<List<String>> listModels() {
        if (!settings.hasApiKey()) return CompletableFuture.completedFuture(List.of());
        return CompletableFuture.supplyAsync(() -> {
            try {
                HttpResponse<String> response = transport.get(baseUrl() + "/models?key=" + settings.apiKey(),
                        Map.of(), settings.timeoutSeconds());
                HttpTransport.checkStatus(response.statusCode(), response.body());
                JsonObject root = Json.parseObject(response.body());
                List<String> models = new ArrayList<>();
                if (root.has("models")) {
                    for (JsonElement element : root.getAsJsonArray("models")) {
                        JsonObject model = element.getAsJsonObject();
                        String name = Json.str(model, "name", "");
                        if (name.startsWith("models/")) name = name.substring("models/".length());
                        models.add(name);
                    }
                }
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
