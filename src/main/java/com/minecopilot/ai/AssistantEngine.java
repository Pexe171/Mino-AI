package com.minecopilot.ai;

import com.minecopilot.ai.cache.CacheKeys;
import com.minecopilot.ai.cache.ResponseCache;
import com.minecopilot.ai.usage.ModelPricing;
import com.minecopilot.ai.usage.RateLimiter;
import com.minecopilot.ai.usage.UsageTracker;
import com.minecopilot.config.AiConfig;
import com.minecopilot.provider.AiProvider;
import com.minecopilot.provider.ChatMessage;
import com.minecopilot.provider.ChatRequest;
import com.minecopilot.provider.ChatResponse;
import com.minecopilot.provider.ProviderException;
import com.minecopilot.provider.ProviderSettings;
import com.minecopilot.provider.TokenUsage;
import com.minecopilot.provider.ToolCallSpec;
import com.minecopilot.provider.ToolDefinition;
import com.minecopilot.tools.ToolContext;
import com.minecopilot.tools.ToolExecutor;
import com.minecopilot.tools.ToolResult;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executor;
import java.util.function.Consumer;

/**
 * Orquestrador do assistente: conversa + loop de ferramentas multi-etapas.
 *
 * <p>Responsabilidades:</p>
 * <ul>
 *   <li>aplicar cache, limite de requisicoes e orcamento de tokens;</li>
 *   <li>registrar consumo e custo por provedor/modelo;</li>
 *   <li>executar ferramentas pedidas pelo modelo e devolver os resultados a
 *       conversa ate o modelo produzir uma resposta final;</li>
 *   <li>respeitar cancelamento (botao de emergencia) em cada etapa.</li>
 * </ul>
 */
public final class AssistantEngine {
    public record Outcome(String text, TokenUsage usage, List<String> toolLog, boolean cached) {}

    private final AiProvider provider;
    private final ProviderSettings settings;
    private final ResponseCache cache;
    private final UsageTracker usageTracker;
    private final ModelPricing pricing;
    private final RateLimiter rateLimiter;
    private final ToolExecutor toolExecutor;
    private final Executor ioExecutor;

    public AssistantEngine(AiProvider provider, ProviderSettings settings, ResponseCache cache,
                           UsageTracker usageTracker, ModelPricing pricing, RateLimiter rateLimiter,
                           ToolExecutor toolExecutor, Executor ioExecutor) {
        this.provider = provider;
        this.settings = settings;
        this.cache = cache;
        this.usageTracker = usageTracker;
        this.pricing = pricing;
        this.rateLimiter = rateLimiter;
        this.toolExecutor = toolExecutor;
        this.ioExecutor = ioExecutor;
    }

    public ProviderSettings settings() {
        return settings;
    }

    /**
     * Executa uma conversa completa (com ferramentas) de forma assincrona.
     *
     * @param context contexto do jogador para as ferramentas (pode ser null se nao houver jogador)
     * @param onProgress recebe texto de progresso ("consultando inventario...")
     */
    public CompletableFuture<Outcome> ask(List<ChatMessage> messages, List<ToolDefinition> tools,
                                         ToolContext context, Consumer<String> onProgress) {
        return ask(tools, context, onProgress, 0, new ArrayList<>(), new ArrayList<>(messages),
                ToolExecutor.newRepeatCounter(), TokenUsage.EMPTY);
    }

    private CompletableFuture<Outcome> ask(List<ToolDefinition> tools,
                                           ToolContext context, Consumer<String> onProgress,
                                           int iteration, List<String> toolLog, List<ChatMessage> working,
                                           Map<String, Integer> repeatCounter, TokenUsage accumulated) {
        if (context != null && context.isCancelled()) {
            return CompletableFuture.completedFuture(new Outcome(
                    "Acao interrompida pelo jogador.", accumulated, toolLog, false));
        }
        if (iteration > AiConfig.maxToolIterations()) {
            return CompletableFuture.completedFuture(new Outcome(
                    "Limite de etapas de ferramentas atingido. Resumo: " + summarize(toolLog),
                    accumulated, toolLog, false));
        }

        List<ChatMessage> conversation = List.copyOf(working);
        int budget = AiConfig.dailyTokenBudget();
        if (budget > 0 && usageTracker != null && (long) usageTracker.tokensToday()
                + TokenEstimator.estimateMessages(conversation) + AiConfig.maxTokens() > budget) {
            return CompletableFuture.completedFuture(new Outcome(
                    "Orçamento diário insuficiente. " + summarize(toolLog), accumulated, toolLog, false));
        }

        ChatRequest request = new ChatRequest(settings.model(), conversation,
                AiConfig.temperature(), AiConfig.maxTokens(),
                context == null || toolLog.size() >= AiConfig.maxToolIterations() ? List.of() : tools);

        String cacheKey = CacheKeys.forRequest(settings.providerId(), request);
        ChatResponse cached = cache == null || context != null ? null : cache.get(cacheKey);
        if (cached != null) {
            return CompletableFuture.completedFuture(new Outcome(cached.content(), accumulated, toolLog, true));
        }

        long waitMillis = rateLimiter == null ? 0 : rateLimiter.reserve(System.currentTimeMillis());
        Executor dispatch = waitMillis <= 0 ? ioExecutor : CompletableFuture.delayedExecutor(
                waitMillis, java.util.concurrent.TimeUnit.MILLISECONDS, ioExecutor);
        var call = CompletableFuture.completedFuture(true).thenComposeAsync(ignored -> {
            if (context != null && context.isCancelled()) {
                return CompletableFuture.<ChatResponse>failedFuture(new java.util.concurrent.CancellationException());
            }
            return provider.chat(request).orTimeout(AiConfig.timeoutSeconds(), java.util.concurrent.TimeUnit.SECONDS);
        }, dispatch);

        return call.handleAsync((response, error) -> {
            if (context != null && context.isCancelled()) {
                return CompletableFuture.completedFuture(new Outcome(
                        "Acao interrompida pelo jogador.", accumulated, toolLog, false));
            }
            if (error != null) {
                Throwable cause = unwrap(error);
                return CompletableFuture.completedFuture(new Outcome(friendlyError(cause), accumulated, toolLog, false));
            }
            TokenUsage usage = accumulated.plus(response.usage());
            double cost = pricing == null ? 0 : pricing.priceFor(settings.model())
                    .cost(response.usage().inputTokens(), response.usage().outputTokens());
            if (usageTracker != null) {
                usageTracker.record(settings.providerId(), settings.model(), response.usage(), cost, false,
                        Instant.now());
            }
            if (cache != null && context == null && !response.hasToolCalls()) {
                cache.put(cacheKey, response);
            }

            if (!response.hasToolCalls() || context == null || toolExecutor == null) {
                return CompletableFuture.completedFuture(
                        new Outcome(response.content(), usage, toolLog, false));
            }
            if (toolLog.size() + response.toolCalls().size() > AiConfig.maxToolIterations()) {
                return CompletableFuture.completedFuture(new Outcome(
                        "Limite de chamadas atingido. " + summarize(toolLog), usage, toolLog, false));
            }
            return runToolCalls(response, tools, context, onProgress, iteration, toolLog, working,
                    repeatCounter, usage);
        }, ioExecutor).thenCompose(future -> future);
    }

    private CompletableFuture<Outcome> runToolCalls(ChatResponse response, List<ToolDefinition> tools,
                                                    ToolContext context, Consumer<String> onProgress,
                                                    int iteration, List<String> toolLog,
                                                    List<ChatMessage> working,
                                                    Map<String, Integer> repeatCounter,
                                                    TokenUsage usage) {
        working.add(ChatMessage.assistantWithToolCalls(response.content(), response.toolCalls()));

        CompletableFuture<Boolean> chain = CompletableFuture.completedFuture(true);
        for (ToolCallSpec call : response.toolCalls()) {
            chain = chain.thenComposeAsync(proceed -> {
                if (context.isCancelled()) return CompletableFuture.completedFuture(false);
                if (!proceed) {
                    var skipped = ToolResult.error("Não executada após falha na mesma sequência");
                    working.add(ChatMessage.toolResult(call.id(), call.name(), skipped.toModelContent()));
                    toolLog.add(call.name() + ": " + skipped.message());
                    return CompletableFuture.completedFuture(false);
                }
                if (onProgress != null) {
                    onProgress.accept("Executando " + call.name() + "...");
                }
                return toolExecutor.execute(call.name(), call.argumentsJson(), context, repeatCounter)
                        .thenApplyAsync(result -> {
                            toolLog.add(call.name() + ": " + result.message());
                            working.add(ChatMessage.toolResult(call.id(), call.name(), result.toModelContent()));
                            return result.isOk();
                        }, ioExecutor);
            }, ioExecutor);
        }
        return chain.thenCompose(ignored -> {
            if (context.isCancelled()) {
                return CompletableFuture.completedFuture(new Outcome(
                        "Acao interrompida pelo jogador.", usage, toolLog, false));
            }
            return ask(tools, context, onProgress, iteration + 1, toolLog, working,
                    repeatCounter, usage);
        });
    }

    private static Throwable unwrap(Throwable error) {
        Throwable cause = error;
        while ((cause instanceof java.util.concurrent.CompletionException
                || cause instanceof java.util.concurrent.ExecutionException)
                && cause.getCause() != null) {
            cause = cause.getCause();
        }
        return cause;
    }

    public static String friendlyError(Throwable cause) {
        if (cause instanceof com.minecopilot.provider.openai.ProviderRuntimeException pre) {
            cause = pre.providerException();
        }
        String message = cause == null ? "erro desconhecido" : cause.getMessage();
        if (cause instanceof ProviderException pe) {
            return switch (pe.kind()) {
                case NOT_CONFIGURED -> "Nenhum provedor configurado: abra as configuracoes e informe API Key, endpoint e modelo.";
                case AUTH -> "A API recusou as credenciais. Verifique a API Key nas configuracoes.";
                case NETWORK -> "Sem conexao com a API (" + message + "). O chat por texto continua local.";
                case RATE_LIMIT -> "Limite de requisicoes atingido. Aguarde um instante e tente de novo.";
                case SERVER -> "O servidor da IA retornou um erro. Tente novamente mais tarde.";
                case INVALID_RESPONSE -> "Resposta inesperada da API: " + message;
                default -> "Falha ao consultar a IA: " + message;
            };
        }
        return "Falha ao consultar a IA: " + com.minecopilot.security.Redaction.redact(
                message == null ? cause.getClass().getSimpleName() : message);
    }

    private static String summarize(List<String> toolLog) {
        return toolLog.isEmpty() ? "nenhuma ferramenta executada" : String.join("; ", toolLog);
    }

    /** Resultado pronto para exibir na tela. */
    public record DisplayResult(String text, List<String> toolLog, boolean cached) {}

    public static DisplayResult display(Outcome outcome) {
        return new DisplayResult(outcome.text(), outcome.toolLog(), outcome.cached());
    }


}
