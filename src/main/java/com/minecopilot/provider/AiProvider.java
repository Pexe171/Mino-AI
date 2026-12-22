package com.minecopilot.provider;

import java.util.List;
import java.util.concurrent.CompletableFuture;

/**
 * Interface comum a todos os provedores de IA.
 *
 * <p>Implementacoes devem ser seguras para uso concorrente e nunca bloquear a
 * thread principal do jogo: todo trabalho de rede acontece nos executores
 * assíncronos do mod.</p>
 */
public interface AiProvider {
    /** Identificador estavel do tipo de provedor, ex.: {@code openai}. */
    String id();

    /** Nome exibivel, ex.: {@code OpenAI}. */
    String displayName();

    /** Envia uma requisicao de chat. */
    CompletableFuture<ChatResponse> chat(ChatRequest request);

    /** Lista os modelos disponiveis na API, quando ela suportar. */
    default CompletableFuture<List<String>> listModels() {
        return CompletableFuture.completedFuture(List.of());
    }

    /** Testa a conexao (endpoint + credenciais) sem consumir muitos tokens. */
    CompletableFuture<ProviderHealth> checkHealth();

    /** Suporta chamadas de ferramenta estruturadas. */
    default boolean supportsTools() {
        return true;
    }
}
