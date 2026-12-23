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
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.CompletableFuture;

/**
 * Provedor Anthropic Claude (Messages API).
 *
 * <p>Regras da API que este provedor respeita:</p>
 * <ul>
 *   <li>system prompts vao no campo {@code system}, nao na lista de mensagens;</li>
 *   <li>os papeis alternam: mensagens seguidas do mesmo papel sao unidas;</li>
 *   <li>resultados de ferramenta viram blocos {@code tool_result} em mensagens
 *       de usuario, e todos os resultados de uma rodada vao juntos;</li>
 *   <li>{@code tool_use} sem resultado (historico cortado) e descartado, para
 *       nunca enviar uma conversa inconsistente.</li>
 * </ul>
 *
 * <p>O Cosmos Pro usa o mesmo formato (endpoint compativel com a Messages API),
 * por isso {@link com.minecopilot.provider.cosmos.CosmosProProvider} herda
 * desta classe trocando apenas identidade, modelo padrao e o cabecalho de
 * autenticacao.</p>
 */
public class AnthropicProvider implements AiProvider {
    public static final String ID = "anthropic";
    private static final String DEFAULT_ENDPOINT = "https://api.anthropic.com/v1";
    private static final String DEFAULT_MODEL = "claude-sonnet-4-5";
    private static final String API_VERSION = "2023-06-01";

    private final String id;
    private final String displayName;
    private final ProviderSettings settings;
    private final HttpTransport transport;
    private final String defaultEndpoint;
    private final String defaultModel;
    private final boolean bearerAuth;

    public AnthropicProvider(ProviderSettings settings, HttpTransport transport) {
        this(ID, "Anthropic Claude", settings, transport, DEFAULT_ENDPOINT, DEFAULT_MODEL, false);
    }

    protected AnthropicProvider(String id, String displayName, ProviderSettings settings,
                                HttpTransport transport, String defaultEndpoint, String defaultModel,
                                boolean bearerAuth) {
        this.id = id;
        this.displayName = displayName;
        this.settings = settings;
        this.transport = transport;
        this.defaultEndpoint = defaultEndpoint;
        this.defaultModel = defaultModel;
        this.bearerAuth = bearerAuth;
    }

    @Override
    public String id() {
        return id;
    }

    @Override
    public String displayName() {
        return displayName;
    }

    /**
     * URL base da API, sem barra final.
     *
     * <p>Aceita o endpoint com ou sem {@code /v1}: a URL base do Cosmos Pro e
     * {@code https://br1-api.cosmospro.dev}, e o SDK oficial da Anthropic
     * acrescenta {@code /v1} sozinho. Aqui a versao e normalizada para que
     * {@code baseUrl() + "/messages"} sempre chegue ao caminho correto.</p>
     */
    String baseUrl() {
        String endpoint = settings.hasEndpoint() ? settings.endpoint() : defaultEndpoint;
        while (endpoint.endsWith("/")) endpoint = endpoint.substring(0, endpoint.length() - 1);
        if (endpoint.isEmpty()) return endpoint;
        if (!endpoint.matches("(?i).*/v\\d+([a-z]*\\d*)?")) {
            endpoint = endpoint + "/v1";
        }
        return endpoint;
    }

    private Map<String, String> headers() {
        if (bearerAuth) {
            return Map.of(
                    "Authorization", "Bearer " + settings.apiKey(),
                    "anthropic-version", API_VERSION);
        }
        return Map.of(
                "x-api-key", settings.apiKey(),
                "anthropic-version", API_VERSION);
    }

    @Override
    public CompletableFuture<ChatResponse> chat(ChatRequest request) {
        if (!settings.hasApiKey()) {
            return CompletableFuture.failedFuture(new ProviderException(
                    ProviderException.Kind.NOT_CONFIGURED, "API Key nao configurada para " + displayName));
        }
        if (baseUrl().isBlank()) {
            return CompletableFuture.failedFuture(new ProviderException(
                    ProviderException.Kind.NOT_CONFIGURED,
                    "Endpoint nao configurado para " + displayName + ": informe a URL da API nas configuracoes"));
        }
        if (request.model().isBlank() && defaultModel.isBlank()) {
            return CompletableFuture.failedFuture(new ProviderException(
                    ProviderException.Kind.NOT_CONFIGURED,
                    "Modelo nao configurado para " + displayName + ": informe um modelo nas configuracoes"));
        }
        return CompletableFuture.supplyAsync(() -> chatBlocking(request), ProviderExecutors.io());
    }

    private ChatResponse chatBlocking(ChatRequest request) {
        String model = request.model().isBlank() ? defaultModel : request.model();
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
                    ProviderException.Kind.INVALID_RESPONSE, "Resposta invalida de " + displayName
                    + ": " + e.getMessage(), e));
        }
    }

    /** Monta o corpo da Messages API a partir da requisicao interna. */
    static JsonObject requestBody(ChatRequest request, String model) {
        JsonObject body = new JsonObject();
        body.addProperty("model", model);
        body.addProperty("max_tokens", Math.max(1, request.maxTokens()));
        // A Messages API aceita temperatura apenas entre 0 e 1.
        body.addProperty("temperature", Math.min(1, Math.max(0, request.temperature())));

        List<String> system = new ArrayList<>();
        Set<String> toolUseIds = new HashSet<>();
        Set<String> toolResultIds = new HashSet<>();
        for (ChatMessage message : request.messages()) {
            for (ToolCallSpec call : message.toolCalls()) toolUseIds.add(call.id());
            if (message.role() == ChatRole.TOOL && message.toolCallId() != null) {
                toolResultIds.add(message.toolCallId());
            }
        }

        List<Entry> entries = new ArrayList<>();
        for (ChatMessage message : request.messages()) {
            switch (message.role()) {
                case SYSTEM -> system.add(message.content());
                case TOOL -> {
                    String callId = message.toolCallId() == null ? "" : message.toolCallId();
                    if (!toolUseIds.contains(callId)) continue;
                    JsonObject block = new JsonObject();
                    block.addProperty("type", "tool_result");
                    block.addProperty("tool_use_id", callId);
                    block.addProperty("content", message.content());
                    append(entries, "user", block);
                }
                case ASSISTANT, USER -> {
                    String role = message.role() == ChatRole.ASSISTANT ? "assistant" : "user";
                    JsonArray blocks = new JsonArray();
                    if (!message.content().isEmpty()) {
                        blocks.add(textBlock(message.content()));
                    }
                    for (ToolCallSpec call : message.toolCalls()) {
                        // Sem resultado correspondente a API recusaria a conversa inteira.
                        if (!toolResultIds.contains(call.id())) continue;
                        JsonObject use = new JsonObject();
                        use.addProperty("type", "tool_use");
                        use.addProperty("id", call.id());
                        use.addProperty("name", call.name());
                        use.add("input", parseArguments(call.argumentsJson()));
                        blocks.add(use);
                    }
                    if (blocks.isEmpty()) {
                        // Turno de assistente sem texto e sem chamada valida nao acrescenta nada.
                        if ("assistant".equals(role)) continue;
                        blocks.add(textBlock("(vazio)"));
                    }
                    for (JsonElement block : blocks) append(entries, role, block.getAsJsonObject());
                }
            }
        }

        JsonArray messages = new JsonArray();
        for (Entry entry : entries) {
            JsonObject message = new JsonObject();
            message.addProperty("role", entry.role());
            message.add("content", entry.content());
            messages.add(message);
        }
        if (messages.isEmpty()) {
            // A API exige ao menos uma mensagem; um historico totalmente descartado ainda pede resposta.
            JsonObject message = new JsonObject();
            message.addProperty("role", "user");
            JsonArray content = new JsonArray();
            content.add(textBlock("(sem historico)"));
            message.add("content", content);
            messages.add(message);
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

    private static JsonObject textBlock(String text) {
        JsonObject block = new JsonObject();
        block.addProperty("type", "text");
        block.addProperty("text", text);
        return block;
    }

    /** Junta blocos seguidos do mesmo papel: a Messages API espera papeis alternados. */
    private static void append(List<Entry> entries, String role, JsonObject block) {
        Entry last = entries.isEmpty() ? null : entries.get(entries.size() - 1);
        if (last != null && last.role().equals(role)) {
            last.content().add(block);
            return;
        }
        JsonArray content = new JsonArray();
        content.add(block);
        entries.add(new Entry(role, content));
    }

    /** Argumentos invalidos viram objeto vazio: o executor de ferramentas reporta o erro ao modelo. */
    private static JsonElement parseArguments(String argumentsJson) {
        if (argumentsJson == null || argumentsJson.isBlank()) return new JsonObject();
        try {
            JsonElement parsed = Json.parse(argumentsJson);
            return parsed != null && parsed.isJsonObject() ? parsed : new JsonObject();
        } catch (RuntimeException e) {
            return new JsonObject();
        }
    }

    /** Interpreta a resposta da Messages API (texto, tool_use e uso de tokens). */
    static ChatResponse parseResponse(JsonObject root, String model) {
        StringBuilder text = new StringBuilder();
        List<ToolCallSpec> calls = new ArrayList<>();
        if (root.has("content") && root.get("content").isJsonArray()) {
            for (JsonElement element : root.getAsJsonArray("content")) {
                if (!element.isJsonObject()) continue;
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
        if (root.has("usage") && root.get("usage").isJsonObject()) {
            JsonObject u = root.getAsJsonObject("usage");
            usage = new TokenUsage(Json.integer(u, "input_tokens", 0), Json.integer(u, "output_tokens", 0));
        }
        String finish = Json.str(root, "stop_reason", "");
        return new ChatResponse(text.toString(), calls, usage, finish, model);
    }

    @Override
    public CompletableFuture<List<String>> listModels() {
        if (!settings.hasApiKey() || baseUrl().isBlank()) {
            return CompletableFuture.completedFuture(List.of());
        }
        return CompletableFuture.supplyAsync(() -> {
            try {
                HttpResponse<String> response = transport.get(baseUrl() + "/models", headers(),
                        settings.timeoutSeconds());
                HttpTransport.checkStatus(response.statusCode(), response.body());
                JsonObject root = Json.parseObject(response.body());
                List<String> models = new ArrayList<>();
                if (root.has("data") && root.get("data").isJsonArray()) {
                    for (JsonElement element : root.getAsJsonArray("data")) {
                        if (!element.isJsonObject()) continue;
                        String modelId = Json.str(element.getAsJsonObject(), "id", "");
                        if (!modelId.isBlank()) models.add(modelId);
                    }
                }
                models.sort(String::compareTo);
                return models;
            } catch (ProviderException e) {
                throw new ProviderRuntimeException(e);
            } catch (RuntimeException e) {
                throw new ProviderRuntimeException(new ProviderException(
                        ProviderException.Kind.INVALID_RESPONSE,
                        "Resposta invalida ao listar modelos de " + displayName + ": " + e.getMessage(), e));
            }
        }, ProviderExecutors.io());
    }

    @Override
    public CompletableFuture<ProviderHealth> checkHealth() {
        if (!settings.hasApiKey()) {
            return CompletableFuture.completedFuture(ProviderHealth.fail("API Key nao configurada"));
        }
        if (baseUrl().isBlank()) {
            return CompletableFuture.completedFuture(
                    ProviderHealth.fail("Endpoint nao configurado: informe a URL da API"));
        }
        return listModels().handle((models, error) -> {
            if (error != null) {
                Throwable cause = error.getCause() == null ? error : error.getCause();
                return ProviderHealth.fail("Falha na conexao: " + cause.getMessage());
            }
            return ProviderHealth.ok("Conexao OK (" + models.size() + " modelos)", models);
        });
    }

    /** Mensagem da Messages API em construcao: papel e blocos de conteudo. */
    private record Entry(String role, JsonArray content) {}
}
