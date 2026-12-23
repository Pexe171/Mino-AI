package com.minecopilot.provider.http;

import com.minecopilot.provider.ProviderException;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Map;

/**
 * Cliente HTTP minimo compartilhado pelos provedores.
 *
 * <p>Usa {@link HttpClient} do JDK 21. Nao registra cabecalhos de
 * autenticacao em nenhuma mensagem de erro.</p>
 */
public final class HttpTransport {
    private final HttpClient client;

    public HttpTransport() {
        this.client = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(20))
                .followRedirects(HttpClient.Redirect.NORMAL)
                .build();
    }

    public HttpResponse<String> postJson(String url, Map<String, String> headers, String body, int timeoutSeconds)
            throws ProviderException {
        HttpRequest.Builder builder = HttpRequest.newBuilder()
                .uri(URI.create(url))
                .timeout(Duration.ofSeconds(Math.max(5, timeoutSeconds)))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(body, StandardCharsets.UTF_8));
        headers.forEach(builder::header);
        return send(builder.build());
    }

    public HttpResponse<String> get(String url, Map<String, String> headers, int timeoutSeconds)
            throws ProviderException {
        HttpRequest.Builder builder = HttpRequest.newBuilder()
                .uri(URI.create(url))
                .timeout(Duration.ofSeconds(Math.max(5, timeoutSeconds)))
                .GET();
        headers.forEach(builder::header);
        return send(builder.build());
    }

    private HttpResponse<String> send(HttpRequest request) throws ProviderException {
        try {
            return client.send(request, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
        } catch (java.net.http.HttpTimeoutException e) {
            throw new ProviderException(ProviderException.Kind.NETWORK, "Tempo esgotado ao contatar a API", e);
        } catch (java.net.UnknownHostException e) {
            throw new ProviderException(ProviderException.Kind.NETWORK, "Host desconhecido: verifique a conexao", e);
        } catch (java.net.ConnectException e) {
            throw new ProviderException(ProviderException.Kind.NETWORK, "Nao foi possivel conectar ao servidor", e);
        } catch (IOException e) {
            throw new ProviderException(ProviderException.Kind.NETWORK, "Falha de rede: " + e.getMessage(), e);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new ProviderException(ProviderException.Kind.OTHER, "Requisicao interrompida", e);
        }
    }

    /** Converte um status HTTP em uma excecao apropriada (ou nada, se 2xx). */
    public static void checkStatus(int status, String body) throws ProviderException {
        if (status >= 200 && status < 300) return;
        String detail = errorDetail(body);
        String suffix = detail.isBlank() ? "" : ": " + detail;
        switch (status) {
            case 401, 403 -> throw new ProviderException(ProviderException.Kind.AUTH,
                    "Credenciais recusadas pela API (HTTP " + status + ")" + suffix);
            case 429 -> throw new ProviderException(ProviderException.Kind.RATE_LIMIT,
                    "Limite de requisicoes atingido (HTTP 429)" + suffix);
            case 404 -> throw new ProviderException(ProviderException.Kind.INVALID_RESPONSE,
                    "Endpoint nao encontrado (HTTP 404)" + suffix);
            default -> {
                if (status >= 500) {
                    throw new ProviderException(ProviderException.Kind.SERVER,
                            "Erro do servidor da API (HTTP " + status + ")" + suffix);
                }
                throw new ProviderException(ProviderException.Kind.OTHER,
                        "Resposta inesperada da API (HTTP " + status + ")" + suffix);
            }
        }
    }

    /**
     * Extrai o motivo do erro informado pela API, ja redigido.
     *
     * <p>Provedores respondem erros em JSON, como
     * {@code {"error":{"message":"..."}}}; mostrar esse motivo ajuda a
     * distinguir chave invalida de modelo sem acesso, por exemplo. Nada de
     * credenciais vaza: o texto passa pela politica de redacao.</p>
     */
    static String errorDetail(String body) {
        if (body == null || body.isBlank()) return "";
        String message = "";
        try {
            com.google.gson.JsonElement parsed = com.minecopilot.util.Json.parse(body);
            if (parsed.isJsonObject()) {
                com.google.gson.JsonObject root = parsed.getAsJsonObject();
                com.google.gson.JsonElement error = root.get("error");
                if (error != null && error.isJsonObject()) {
                    message = com.minecopilot.util.Json.str(error.getAsJsonObject(), "message", "");
                } else if (error != null && error.isJsonPrimitive()) {
                    message = error.getAsString();
                } else {
                    message = com.minecopilot.util.Json.str(root, "message", "");
                }
            }
        } catch (RuntimeException ignored) {
            // corpo nao e JSON: usa o texto cru abaixo
        }
        if (message.isBlank()) message = body;
        message = com.minecopilot.security.Redaction.redact(message).replaceAll("\\s+", " ").trim();
        return message.length() > 240 ? message.substring(0, 240) + "…" : message;
    }
}
