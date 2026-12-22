package com.minecopilot.assistant;

import com.minecopilot.ai.AssistantEngine;
import com.minecopilot.ai.ContextBuilder;
import com.minecopilot.ai.SystemPrompts;
import com.minecopilot.ai.cache.ResponseCache;
import com.minecopilot.ai.usage.ModelPricing;
import com.minecopilot.ai.usage.RateLimiter;
import com.minecopilot.ai.usage.UsageTracker;
import com.minecopilot.config.AiConfig;
import com.minecopilot.knowledge.KnowledgeSearch;
import com.minecopilot.knowledge.ModIndexer;
import com.minecopilot.memory.MemoryStore;
import com.minecopilot.navigation.WaypointManager;
import com.minecopilot.navigation.Pathfinder;
import com.minecopilot.provider.AiProvider;
import com.minecopilot.provider.ChatMessage;
import com.minecopilot.provider.ProviderRegistry;
import com.minecopilot.provider.ProviderSettings;
import com.minecopilot.provider.http.HttpTransport;
import com.minecopilot.security.PermissionLevel;
import com.minecopilot.security.PermissionManager;
import com.minecopilot.security.SecretStore;
import com.minecopilot.tools.AgentSession;
import com.minecopilot.tools.ToolContext;
import com.minecopilot.tools.ToolExecutor;
import com.minecopilot.tools.ToolRegistry;
import com.minecopilot.tools.builtin.ListModsTool;
import com.minecopilot.tools.builtin.NavigateTool;
import com.minecopilot.tools.builtin.NearbyEntitiesTool;
import com.minecopilot.tools.builtin.PlayerStatusTool;
import com.minecopilot.tools.builtin.RecipeLookupTool;
import com.minecopilot.tools.builtin.SearchItemsTool;
import com.minecopilot.tools.builtin.WaypointTool;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executor;
import java.util.function.Consumer;

/**
 * Servico central do MineCopilot: um por servidor logico.
 *
 * <p>Concentra estado (memoria, conhecimento, ferramentas, sessoes) e expoe
 * operacoes assincronas que nunca bloqueiam o tick. A UI do cliente fala com
 * ele por pacotes de rede.</p>
 */
public final class AssistantService {
    private final MinecraftServer server;
    private final SecretStore secrets;
    private final MemoryStore memory;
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

    private volatile AgentSession activeAgent;
    private volatile AiProvider provider;

    public AssistantService(MinecraftServer server, SecretStore secrets, MemoryStore memory,
                            KnowledgeSearch knowledge, ModIndexer indexState, Executor ioExecutor) {
        this.server = server;
        this.secrets = secrets;
        this.memory = memory;
        this.knowledge = knowledge;
        this.indexState = indexState;
        this.ioExecutor = ioExecutor;
        this.waypoints = new WaypointManager();
        this.pathfinder = new Pathfinder();
        this.permissions = new PermissionManager(PermissionLevel.ACT);
        this.toolRegistry = new ToolRegistry(permissions);
        this.transport = new HttpTransport();
        this.usageTracker = new UsageTracker();
        this.cache = new ResponseCache(AiConfig.cacheMaxEntries(), Duration.ofMinutes(AiConfig.cacheTtlMinutes()));
        this.rateLimiter = new RateLimiter(AiConfig.requestsPerMinute());
        this.pricing = new ModelPricing(java.util.Map.of());
        this.toolExecutor = new ToolExecutor(toolRegistry, command -> server.execute(command), 2);

        registerTools();
    }

    private void registerTools() {
        toolRegistry.register(new PlayerStatusTool());
        toolRegistry.register(new SearchItemsTool());
        toolRegistry.register(new RecipeLookupTool());
        toolRegistry.register(new ListModsTool(() -> modsSnapshot()));
        toolRegistry.register(new NearbyEntitiesTool());
        toolRegistry.register(new WaypointTool(waypoints));
        toolRegistry.register(new NavigateTool(waypoints, pathfinder));
    }

    public List<com.minecopilot.knowledge.ModInfo> modsSnapshot() {
        return indexState.indexedMods() == 0 ? List.of() : discoveryMods();
    }

    private List<com.minecopilot.knowledge.ModInfo> discoveryMods() {
        return com.minecopilot.knowledge.neoforge.ModDiscovery.installedMods();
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

    public String maskedSecret(String providerId) {
        return ProviderSettings.mask(secrets.get(providerId));
    }

    public CompletableFuture<com.minecopilot.provider.ProviderHealth> testProvider(String providerId) {
        ProviderSettings settings = settingsFor(providerId);
        return ProviderRegistry.create(settings, transport).checkHealth();
    }

    public CompletableFuture<List<String>> listModels(String providerId) {
        return ProviderRegistry.create(settingsFor(providerId), transport).listModels();
    }

    // --- Conversa --------------------------------------------------------

    public AssistantEngine engine() {
        return new AssistantEngine(provider(), settingsFor(provider().id()), cache, usageTracker, pricing,
                rateLimiter, toolExecutor, ioExecutor);
    }

    /**
     * Envia uma pergunta em nome do jogador.
     *
     * @param onProgress chamado na thread do servidor com textos curtos de progresso
     * @param onDone     chamado na thread do servidor com a resposta final
     */
    public CompletableFuture<AssistantEngine.Outcome> ask(ServerPlayer player, String question,
                                                          Consumer<String> onProgress,
                                                          Consumer<AssistantEngine.Outcome> onDone) {
        List<ChatMessage> messages = new ArrayList<>();
        boolean toolsEnabled = AiConfig.toolsEnabled();
        messages.add(ChatMessage.system(SystemPrompts.forChat(toolsEnabled)));

        String memorySummary = knowledgeSummary(question);
        if (!memorySummary.isBlank()) {
            messages.add(ChatMessage.system("Conhecimento relevante do modpack:\n" + memorySummary));
        }
        messages.add(ChatMessage.user(question));

        ToolContext context = new ToolContext(player, new java.util.concurrent.atomic.AtomicBoolean(), null);
        List<com.minecopilot.provider.ToolDefinition> tools = toolsEnabled
                ? toolRegistry.definitions(permissions.limit())
                : List.of();

        return engine().ask(messages, tools, toolsEnabled ? context : null, onProgress)
                .thenApply(outcome -> {
                    server.execute(() -> onDone.accept(outcome));
                    return outcome;
                });
    }

    /** Resumo do conhecimento relevante para injetar no prompt. */
    public String knowledgeSummary(String query) {
        if (knowledge.size() == 0) return "";
        var hits = knowledge.search(query, 8);
        return knowledge.summarize(hits, 1500);
    }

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

    public AgentSession startAgent(ServerPlayer player, String goal) {
        AgentSession session = new AgentSession(player.getUUID(), goal);
        activeAgent = session;
        return session;
    }

    /** Botao de emergencia: cancela o agente ativo imediatamente. */
    public boolean emergencyStop() {
        AgentSession session = activeAgent;
        if (session == null) return false;
        session.cancel("Interrompido pelo jogador");
        return true;
    }

    public MinecraftServer server() {
        return server;
    }
}
