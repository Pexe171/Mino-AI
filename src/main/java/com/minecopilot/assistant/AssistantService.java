package com.minecopilot.assistant;

import com.minecopilot.ai.AssistantEngine;
import com.minecopilot.ai.SystemPrompts;
import com.minecopilot.ai.cache.ResponseCache;
import com.minecopilot.ai.usage.ModelPricing;
import com.minecopilot.ai.usage.RateLimiter;
import com.minecopilot.ai.usage.UsageTracker;
import com.minecopilot.autonomy.AutonomyController;
import com.minecopilot.config.AiConfig;
import com.minecopilot.knowledge.KnowledgeSearch;
import com.minecopilot.knowledge.ModIndexer;
import com.minecopilot.memory.Conversation;
import com.minecopilot.memory.MemoryStore;
import com.minecopilot.navigation.Pathfinder;
import com.minecopilot.navigation.WaypointManager;
import com.minecopilot.net.AssistantReplyPayload;
import com.minecopilot.net.ConfirmRequestPayload;
import com.minecopilot.net.HistoryPayload;
import com.minecopilot.provider.AiProvider;
import com.minecopilot.provider.ChatMessage;
import com.minecopilot.provider.ProviderRegistry;
import com.minecopilot.provider.ProviderSettings;
import com.minecopilot.provider.ToolDefinition;
import com.minecopilot.provider.http.HttpTransport;
import com.minecopilot.security.PermissionLevel;
import com.minecopilot.security.PermissionManager;
import com.minecopilot.security.SecretStore;
import com.minecopilot.tools.AgentSession;
import com.minecopilot.tools.ToolContext;
import com.minecopilot.tools.ToolExecutor;
import com.minecopilot.tools.ToolRegistry;
import com.minecopilot.tools.builtin.AgentTaskTool;
import com.minecopilot.tools.builtin.ListModsTool;
import com.minecopilot.tools.builtin.NavigateTool;
import com.minecopilot.tools.builtin.NearbyEntitiesTool;
import com.minecopilot.tools.builtin.PlayerStatusTool;
import com.minecopilot.tools.builtin.RecipeLookupTool;
import com.minecopilot.tools.builtin.ScanSurroundingsTool;
import com.minecopilot.tools.builtin.SearchItemsTool;
import com.minecopilot.tools.builtin.WaypointTool;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.PacketDistributor;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Executor;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Consumer;

/**
 * Servico central do MineCopilot: um por servidor logico.
 *
 * <p>Concentra estado (memoria, conhecimento, ferramentas, sessoes) e expoe
 * operacoes assincronas que nunca bloqueiam o tick. A UI do cliente fala com
 * ele por pacotes de rede.</p>
 *
 * <p>Memoria: cada jogador tem uma conversa propria, persistida no
 * {@link MemoryStore}. Apenas o texto do jogador e a resposta final do
 * assistente sao gravados (resultados intermediarios de ferramentas ficam fora
 * para nao poluir o historico nem reenviar pares invalidos ao provedor).</p>
 */
public final class AssistantService {
    /** Tempo que uma confirmacao de acao perigosa espera pelo jogador. */
    public static final long CONFIRMATION_TTL_MILLIS = 180_000;

    private final MinecraftServer server;
    private final SecretStore secrets;
    private final MemoryStore memory;
    private final ConversationHistory history;
    private final KnowledgeSearch knowledge;
    private final ModIndexer indexState;
    private final WaypointManager waypoints;
    private final Pathfinder pathfinder;
    private final PermissionManager permissions;
    private final ToolRegistry toolRegistry;
    private final ToolExecutor toolExecutor;
    private final UsageTracker usageTracker;
    private final ResponseCache cache;
    private final RateLimiter rateLimiter;
    private final HttpTransport transport;
    private final Executor ioExecutor;
    private final ModelPricing pricing;

    private final AutonomyController autonomy = new AutonomyController();
    private final PendingApprovals approvals = new PendingApprovals();
    private final Map<UUID, Long> conversations = new ConcurrentHashMap<>();
    private final Map<UUID, AtomicBoolean> activeAsks = new ConcurrentHashMap<>();

    private volatile AgentSession activeAgent;
    private volatile AiProvider provider;

    public AssistantService(MinecraftServer server, SecretStore secrets, MemoryStore memory,
                            KnowledgeSearch knowledge, ModIndexer indexState, Executor ioExecutor) {
        this.server = server;
        this.secrets = secrets;
        this.memory = memory;
        this.history = new ConversationHistory(memory);
        this.knowledge = knowledge;
        this.indexState = indexState;
        this.ioExecutor = ioExecutor;
        this.waypoints = new WaypointManager();
        this.pathfinder = new Pathfinder();
        this.permissions = new PermissionManager(AiConfig.maxPermission());
        this.toolRegistry = new ToolRegistry(permissions);
        this.transport = new HttpTransport();
        this.usageTracker = new UsageTracker();
        this.cache = new ResponseCache(AiConfig.cacheMaxEntries(), Duration.ofMinutes(AiConfig.cacheTtlMinutes()));
        this.rateLimiter = new RateLimiter(AiConfig.requestsPerMinute());
        this.pricing = new ModelPricing(Map.of());
        this.toolExecutor = new ToolExecutor(toolRegistry, command -> server.execute(command), 2);
        this.permissions.setConfirmationHandler(this::requestConfirmation);

        registerTools();
    }

    private void registerTools() {
        toolRegistry.register(new PlayerStatusTool());
        toolRegistry.register(new SearchItemsTool());
        toolRegistry.register(new RecipeLookupTool());
        toolRegistry.register(new ListModsTool(this::modsSnapshot));
        toolRegistry.register(new NearbyEntitiesTool());
        toolRegistry.register(new WaypointTool(waypoints));
        toolRegistry.register(new NavigateTool(waypoints, pathfinder));
        toolRegistry.register(new ScanSurroundingsTool());
        toolRegistry.register(new AgentTaskTool());
    }

    public List<com.minecopilot.knowledge.ModInfo> modsSnapshot() {
        return indexState.indexedMods() == 0 ? List.of()
                : com.minecopilot.knowledge.neoforge.ModDiscovery.installedMods();
    }

    // --- Configuracao de provedor ----------------------------------------

    public ProviderSettings settingsFor(String providerId) {
        return new ProviderSettings(providerId, AiConfig.endpointFor(providerId), secrets.get(providerId),
                AiConfig.modelFor(providerId), AiConfig.temperature(), AiConfig.maxTokens(),
                AiConfig.timeoutSeconds(), providerId.equals(AiConfig.defaultProvider()));
    }

    public String defaultProviderId() {
        return AiConfig.defaultProvider();
    }

    public AiProvider provider() {
        String id = defaultProviderId();
        AiProvider current = provider;
        if (current != null && current.id().equals(id)) return current;
        synchronized (this) {
            current = ProviderRegistry.create(settingsFor(id), transport);
            provider = current;
            return current;
        }
    }

    public List<String> providerIds() {
        return List.copyOf(ProviderRegistry.all().keySet());
    }

    public void setSecret(String providerId, String apiKey) {
        secrets.put(providerId, apiKey);
        provider = null;
    }

    /**
     * Aplica chave, endpoint e modelo digitados pelo jogador.
     *
     * <p>Roda fora da thread do servidor (IO de arquivo); a leitura dos
     * valores TOML e a gravacao do cofre acontecem aqui mesmo. O endpoint e o
     * modelo so sobrescrevem o TOML quando vieram preenchidos, para nao apagar
     * um padrao bom com campo vazio.</p>
     *
     * @return resumo seguro (nada da chave em texto) para exibir ao jogador
     */
    public synchronized String applyProviderSettings(String providerId, String apiKey,
                                                     String endpoint, String model) {
        String id = com.minecopilot.security.ProviderConfigInput.cleanProviderId(providerId);
        if (id.isEmpty() || ProviderRegistry.get(id) == null) {
            return "Provedor desconhecido: " + id;
        }
        String key = com.minecopilot.security.ProviderConfigInput.cleanKey(apiKey);
        String end = com.minecopilot.security.ProviderConfigInput.cleanEndpoint(endpoint);
        String mod = com.minecopilot.security.ProviderConfigInput.cleanModel(model);

        boolean changed = false;
        if (!key.isEmpty()) {
            secrets.put(id, key);
            changed = true;
        }
        if (!end.isEmpty()) {
            AiConfig.setEndpoint(id, end);
            changed = true;
        }
        if (!mod.isEmpty()) {
            AiConfig.setModel(id, mod);
            changed = true;
        }
        if (!id.equals(defaultProviderId())) {
            AiConfig.setDefaultProvider(id);
            changed = true;
        }
        if (!changed) return "Nada para salvar.";
        AiConfig.persist();
        provider = null;

        StringBuilder message = new StringBuilder("Configuracao salva para ")
                .append(ProviderRegistry.get(id).displayName()).append('.');
        message.append(" Chave: ").append(key.isEmpty()
                ? (secrets.has(id) ? "mantida (" + maskedSecret(id) + ")" : "nao informada")
                : "atualizada (" + maskedSecret(id) + ")");
        message.append(" Endpoint: ").append(AiConfig.endpointFor(id).isBlank()
                ? "(padrao do provedor)" : AiConfig.endpointFor(id));
        message.append(" Modelo: ").append(AiConfig.modelFor(id).isBlank()
                ? "(padrao do provedor)" : AiConfig.modelFor(id));
        return message.toString();
    }

    public String maskedSecret(String providerId) {
        return ProviderSettings.mask(secrets.get(providerId));
    }

    public CompletableFuture<com.minecopilot.provider.ProviderHealth> testProvider(String providerId) {
        return ProviderRegistry.create(settingsFor(providerId), transport).checkHealth();
    }

    public CompletableFuture<List<String>> listModels(String providerId) {
        return ProviderRegistry.create(settingsFor(providerId), transport).listModels();
    }

    // --- Conversa --------------------------------------------------------

    public AssistantEngine engine() {
        AiProvider active = provider();
        return new AssistantEngine(active, settingsFor(active.id()), cache, usageTracker, pricing,
                rateLimiter, toolExecutor, ioExecutor);
    }

    /**
     * Envia uma pergunta em nome do jogador.
     *
     * <p>A montagem do contexto (memoria + conhecimento) roda no executor de IO;
     * a chamada da IA e as ferramentas seguem assincronas. O contexto de
     * ferramentas compartilha um sinal de cancelamento com a parada de
     * emergencia.</p>
     *
     * @param onProgress chamado na thread do servidor com textos curtos de progresso
     * @param onDone     chamado na thread do servidor com a resposta final
     */
    public CompletableFuture<AssistantEngine.Outcome> ask(ServerPlayer player, String question,
                                                          Consumer<String> onProgress,
                                                          Consumer<AssistantEngine.Outcome> onDone) {
        UUID playerId = player.getUUID();
        AtomicBoolean cancelled = new AtomicBoolean();
        activeAsks.put(playerId, cancelled);

        boolean toolsEnabled = AiConfig.toolsEnabled();
        return CompletableFuture
                .supplyAsync(() -> buildMessages(player, question), ioExecutor)
                .thenCompose(messages -> {
                    if (cancelled.get()) {
                        return CompletableFuture.completedFuture(new AssistantEngine.Outcome(
                                "Acao interrompida pelo jogador.", com.minecopilot.provider.TokenUsage.EMPTY,
                                List.of(), false));
                    }
                    // Se o agente ja esta ativo para este jogador, as ferramentas
                    // compartilham a sessao: a parada de emergencia cancela tudo.
                    AgentSession session = activeAgent;
                    if (session != null && !session.playerId().equals(playerId)) session = null;
                    ToolContext context = new ToolContext(player, cancelled, session);
                    List<ToolDefinition> tools = toolsEnabled
                            ? toolRegistry.definitions(permissions.limit())
                            : List.of();
                    return engine().ask(messages, tools, toolsEnabled ? context : null, onProgress);
                })
                .thenApply(outcome -> {
                    server.execute(() -> onDone.accept(outcome));
                    return outcome;
                })
                .whenComplete((outcome, error) -> {
                    activeAsks.remove(playerId, cancelled);
                    if (outcome != null) {
                        String answer = outcome.text();
                        ioExecutor.execute(() -> history.appendAnswer(
                                conversationOf(playerId, player.getGameProfile().getName()), answer));
                    }
                });
    }

    /**
     * Monta system prompt + historico persistido + conhecimento relevante.
     *
     * <p>Roda no executor de IO. A pergunta entra no pedido mesmo se a
     * gravacao da memoria falhar.</p>
     */
    private List<ChatMessage> buildMessages(ServerPlayer player, String question) {
        boolean toolsEnabled = AiConfig.toolsEnabled();
        List<ChatMessage> messages = new ArrayList<>();
        messages.add(ChatMessage.system(SystemPrompts.forChat(toolsEnabled)));

        String knowledgeSummary = knowledgeSummary(question);
        if (!knowledgeSummary.isBlank()) {
            messages.add(ChatMessage.system("Conhecimento relevante do modpack:\n" + knowledgeSummary));
        }

        long conversationId = conversationOf(player.getUUID(), player.getGameProfile().getName());
        messages.addAll(history.forPrompt(conversationId, question, AiConfig.historyMaxMessages()));
        return messages;
    }

    /**
     * Conversa persistida do jogador, criada uma unica vez e lembrada por
     * preferencia (sobrevive a reinicios do servidor).
     */
    private long conversationOf(UUID playerId, String playerName) {
        return conversations.computeIfAbsent(playerId, id -> {
            String key = "conversation." + id;
            String saved = memory.preference(key, "");
            if (!saved.isBlank()) {
                try {
                    return Long.parseLong(saved.trim());
                } catch (NumberFormatException ignored) {
                    // valor invalido: cria outra
                }
            }
            Conversation conversation = memory.createConversation(
                    "Chat de " + (playerName == null || playerName.isBlank() ? id.toString().substring(0, 8)
                            : playerName));
            memory.setPreference(key, String.valueOf(conversation.id()));
            return conversation.id();
        });
    }

    /** Apaga o historico persistido do jogador (botao Limpar). */
    public CompletableFuture<Void> clearHistory(ServerPlayer player) {
        UUID playerId = player.getUUID();
        String playerName = player.getGameProfile().getName();
        return CompletableFuture.runAsync(
                () -> history.clear(conversationOf(playerId, playerName)), ioExecutor);
    }

    /** Ultimas mensagens salvas, para a tela reabrir com a conversa anterior. */
    public CompletableFuture<List<HistoryPayload.Entry>> history(ServerPlayer player) {
        UUID playerId = player.getUUID();
        String playerName = player.getGameProfile().getName();
        return CompletableFuture.supplyAsync(() -> history.recent(conversationOf(playerId, playerName),
                com.minecopilot.config.GeneralConfig.chatHistoryDisplay()), ioExecutor);
    }

    /** Resumo do conhecimento relevante para injetar no prompt. */
    public String knowledgeSummary(String query) {
        if (knowledge.size() == 0) return "";
        var hits = knowledge.search(query, 8);
        return knowledge.summarize(hits, 1500);
    }

    // --- Confirmacao de acoes perigosas ---------------------------------

    /**
     * Chamado pelo executor quando uma ferramenta exige confirmacao.
     *
     * <p>Sempre roda no despacho para a thread do servidor antes de falar com
     * a conexao do jogador.</p>
     */
    private void requestConfirmation(PermissionManager.PendingAction action) {
        server.execute(() -> {
            if (!(action.requester() instanceof ServerPlayer player) || player.connection == null) {
                action.onDenied().accept("Jogador indisponivel para confirmar a acao");
                return;
            }
            PendingApprovals.Pending pending = new PendingApprovals.Pending(
                    action.toolName(), action.description(), System.currentTimeMillis(),
                    action.onApproved(), action.onDenied());
            if (!approvals.offer(player.getUUID(), pending)) {
                action.onDenied().accept("Ja existe uma confirmacao pendente; responda antes de pedir outra");
                return;
            }
            PacketDistributor.sendToPlayer(player, new ConfirmRequestPayload(
                    action.toolName(), action.description()));
        });
    }

    /** Resposta do jogador a uma confirmacao (vinda do cliente). */
    public void resolveConfirmation(ServerPlayer player, boolean approved) {
        PendingApprovals.Resolution resolution = approvals.resolve(player.getUUID(), approved,
                System.currentTimeMillis(), CONFIRMATION_TTL_MILLIS);
        String feedback = switch (resolution) {
            case APPROVED -> "Acao aprovada pelo jogador";
            case DENIED -> "Acao negada pelo jogador";
            case EXPIRED -> "Confirmacao expirada; acao cancelada";
            case NONE -> "Nenhuma confirmacao pendente";
        };
        PacketDistributor.sendToPlayer(player, AssistantReplyPayload.progress(feedback));
    }

    private void sweepApprovals() {
        approvals.sweep(System.currentTimeMillis(), CONFIRMATION_TTL_MILLIS);
    }

    // --- Agente autonomo -------------------------------------------------

    public void tickAutonomy() {
        sweepApprovals();
        autonomy.tick(server);
        AgentSession session = activeAgent;
        if (session != null && !autonomy.isBusy()) {
            if (!session.isCancelled()) session.setState(AgentSession.State.FINISHED);
            autonomy.detach();
            activeAgent = null;
        }
    }

    /**
     * Devolve a sessao ativa do agente (ou cria uma).
     *
     * <p>Reaproveita a sessao existente para que a tecla de emergencia cancele
     * todas as tarefas encadeadas pela IA na mesma conversa.</p>
     */
    public AgentSession startAgent(ServerPlayer player, String goal) {
        AgentSession existing = activeAgent;
        if (existing != null && !existing.isCancelled()) {
            existing.setLastStep(goal);
            return existing;
        }
        AgentSession session = new AgentSession(player.getUUID(), goal);
        activeAgent = session;
        autonomy.attach(session);
        return session;
    }

    /** Botao de emergencia: cancela pergunta, agente e confirmacoes pendentes. */
    public boolean emergencyStop(ServerPlayer player) {
        boolean stopped = approvals.hasPending(player.getUUID());
        AtomicBoolean ask = activeAsks.get(player.getUUID());
        if (ask != null) {
            ask.set(true);
            stopped = true;
        }
        if (autonomy.isBusy()) {
            autonomy.stop("Interrompido pelo jogador");
            stopped = true;
        }
        approvals.resolve(player.getUUID(), false, System.currentTimeMillis(), CONFIRMATION_TTL_MILLIS);
        AgentSession session = activeAgent;
        if (session != null) {
            session.cancel("Interrompido pelo jogador");
            activeAgent = null;
            stopped = true;
        }
        return stopped;
    }

    /** Jogador saiu: nada do que ele pediu continua rodando. */
    public void onPlayerLeft(ServerPlayer player) {
        AtomicBoolean ask = activeAsks.get(player.getUUID());
        if (ask != null) ask.set(true);
        approvals.resolve(player.getUUID(), false, System.currentTimeMillis(), CONFIRMATION_TTL_MILLIS);
        AgentSession session = activeAgent;
        if (session != null && session.playerId().equals(player.getUUID())) {
            autonomy.stop("Jogador saiu do servidor");
            session.cancel("Jogador saiu do servidor");
            activeAgent = null;
        }
    }

    // --- Acessores -------------------------------------------------------

    public KnowledgeSearch knowledge() {
        return knowledge;
    }

    public MemoryStore memory() {
        return memory;
    }

    public UsageTracker usage() {
        return usageTracker;
    }

    public ResponseCache cache() {
        return cache;
    }

    public WaypointManager waypoints() {
        return waypoints;
    }

    public PermissionManager permissions() {
        return permissions;
    }

    public ToolRegistry tools() {
        return toolRegistry;
    }

    public ModIndexer indexState() {
        return indexState;
    }

    public AgentSession activeAgent() {
        return activeAgent;
    }

    public AutonomyController autonomy() {
        return autonomy;
    }

    public PendingApprovals approvals() {
        return approvals;
    }

    public MinecraftServer server() {
        return server;
    }
}
