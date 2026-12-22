package com.minecopilot.provider.openai;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.minecopilot.provider.AiProvider;
import com.minecopilot.provider.ChatRequest;
import com.minecopilot.provider.ChatResponse;
import com.minecopilot.provider.ProviderException;
import com.minecopilot.provider.ProviderHealth;
import com.minecopilot.provider.ProviderSettings;
import com.minecopilot.provider.http.HttpTransport;
import com.minecopilot.util.Json;

import java.net.http.HttpResponse;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;

/**
 * Provedor compativel com a API de chat completions da OpenAI.
 *
 * <p>Serve tambem de base para Cosmos Pro e para qualquer outro endpoint
 * compativel (Ollama, LM Studio, vLLM, OpenRouter...). O endpoint e sempre
 * configuravel; o padrao so e usado quando o usuario nao informa um.</p>
 */
public class OpenAiCompatibleProvider implements AiProvider {
    protected static final String DEFAULT_ENDPOINT = "https://api.openai.com/v1";

    private final String id;
    private final String displayName;
    private final ProviderSettings settings;
    private final HttpTransport transport;
    private final String defaultEndpoint;

    public OpenAiCompatibleProvider(String id, String displayName, ProviderSettings settings,
                                    HttpTransport transport) {
        this(id, displayName, settings, transport, DEFAULT_ENDPOINT);
    }

    public OpenAiCompatibleProvider(String id, String displayName, ProviderSettings settings,
                                    HttpTransport transport, String defaultEndpoint) {
        this.id = id;
        this.displayName = displayName;
        this.settings = settings;
        this.transport = transport;
        this.defaultEndpoint = defaultEndpoint;
    }

    @Override
    public String id() {
        return id;
    }

    @Override
    public String displayName() {
        return displayName;
    }

    protected String baseUrl() {
        String endpoint = settings.hasEndpoint() ? settings.endpoint() : defaultEndpoint;
        while (endpoint.endsWith("/")) endpoint = endpoint.substring(0, endpoint.length() - 1);
        return endpoint;
    }

    protected Map<String, String> headers() {
        return Map.of("Authorization", "Bearer " + settings.apiKey());
    }

    @Override
    public CompletableFuture<ChatResponse> chat(ChatRequest request) {
        if (!settings.hasApiKey()) {
            return CompletableFuture.failedFuture(
                    new ProviderException(ProviderException.Kind.NOT_CONFIGURED,
                            "API Key nao configurada para " + displayName));
        }
        return CompletableFuture.supplyAsync(() -> chatBlocking(request), ProviderExecutors.io());
    }

    private ChatResponse chatBlocking(ChatRequest request) {
        String body = Json.toJson(OpenAiFormat.requestBody(request));
        try {
            HttpResponse<String> response = transport.postJson(
                    baseUrl() + "/chat/completions", headers(), body, settings.timeoutSeconds());
            HttpTransport.checkStatus(response.statusCode(), response.body());
            JsonObject root = Json.parseObject(response.body());
            OpenAiFormat.Parsed parsed = OpenAiFormat.parseResponse(root);
            return new ChatResponse(parsed.content(), parsed.toolCalls(), parsed.usage(),
                    parsed.finishReason(), parsed.model().isEmpty() ? request.model() : parsed.model());
        } catch (ProviderException e) {
            throw new ProviderRuntimeException(e);
        } catch (RuntimeException e) {
            throw new ProviderRuntimeException(new ProviderException(
                    ProviderException.Kind.INVALID_RESPONSE, "Resposta invalida da API: " + e.getMessage(), e));
        }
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
                    for (var element : root.getAsJsonArray("data")) {
                        JsonObject model = element.getAsJsonObject();
                        if (model.has("id")) models.add(model.get("id").getAsString());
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
            return ProviderHealth.ok("Conexao OK (" + models.size() + " modelos disponiveis)", models);
        });
    }
}
