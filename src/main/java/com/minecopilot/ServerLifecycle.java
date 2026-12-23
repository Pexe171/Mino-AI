package com.minecopilot;

import com.minecopilot.assistant.AssistantService;
import com.minecopilot.config.GeneralConfig;
import com.minecopilot.knowledge.KnowledgeSearch;
import com.minecopilot.knowledge.ModIndexer;
import com.minecopilot.knowledge.adapters.ModAdapter;
import com.minecopilot.knowledge.neoforge.KnowledgeIndexer;
import com.minecopilot.knowledge.neoforge.ModDiscovery;
import com.minecopilot.knowledge.neoforge.RecipeModAdapter;
import com.minecopilot.memory.JsonMemoryStore;
import com.minecopilot.memory.MemoryStore;
import com.minecopilot.memory.SqliteMemoryStore;
import com.minecopilot.provider.openai.ProviderExecutors;
import com.minecopilot.security.SecretStore;
import net.minecraft.server.MinecraftServer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.loading.FMLPaths;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Ciclo de vida do assistente no servidor logico.
 *
 * <p>Inicializa memoria, cofre de segredos e indexacao quando o mundo carrega,
 * e encerra tudo ao parar. Nenhuma etapa pesada roda no tick: a indexacao vai
 * para um executor dedicado.</p>
 */
public final class ServerLifecycle {
    private static final Map<MinecraftServer, AssistantService> SERVICES = new ConcurrentHashMap<>();
    private static final Map<MinecraftServer, ExecutorService> EXECUTORS = new ConcurrentHashMap<>();
    private static final Map<MinecraftServer, Path> USAGE_FILES = new ConcurrentHashMap<>();

    public static AssistantService get(MinecraftServer server) {
        return SERVICES.get(server);
    }

    @SubscribeEvent
    public void onServerStarted(ServerStartedEvent event) {
        MinecraftServer server = event.getServer();
        Path configDir = FMLPaths.CONFIGDIR.get();

        ExecutorService executor = Executors.newFixedThreadPool(2,
                com.minecopilot.provider.openai.ProviderExecutors.namedFactory("MineCopilot-Index"));
        EXECUTORS.put(server, executor);

        SecretStore secrets = new SecretStore(configDir);
        secrets.load();

        Path dataDir = FMLPaths.GAMEDIR.get().resolve("minecopilot");
        MemoryStore memory = openMemory(dataDir);

        KnowledgeSearch knowledge = new KnowledgeSearch();
        ModIndexer indexState = new ModIndexer();
        List<ModAdapter> adapters = new ArrayList<>(ModDiscovery.defaultAdapters());
        adapters.add(new RecipeModAdapter(server));
        KnowledgeIndexer indexer = new KnowledgeIndexer(knowledge, indexState, adapters);

        AssistantService service = new AssistantService(server, secrets, memory, knowledge, indexState, executor);
        Path usageFile = dataDir.resolve("usage.json");
        service.usage().load(com.minecopilot.ai.usage.UsagePersistence.load(usageFile));
        USAGE_FILES.put(server, usageFile);
        SERVICE_INDEXERS.put(server, indexer);
        SERVICES.put(server, service);

        executor.submit(indexer::indexAll);
        MineCopilot.LOGGER.info("MineCopilot pronto em {}", dataDir);
    }

    private static final Map<MinecraftServer, KnowledgeIndexer> SERVICE_INDEXERS = new ConcurrentHashMap<>();

    @SubscribeEvent
    public void onStopping(net.neoforged.neoforge.event.server.ServerStoppingEvent event) {
        var service = get(event.getServer());
        if (service != null) service.shutdown();
    }

    @SubscribeEvent
    public void onDimension(net.neoforged.neoforge.event.entity.player.PlayerEvent.PlayerChangedDimensionEvent event) {
        if (event.getEntity() instanceof net.minecraft.server.level.ServerPlayer player) {
            var service = get(player.getServer());
            if (service != null) service.onPlayerLeft(player);
        }
    }

    @SubscribeEvent
    public void onServerStopped(ServerStoppedEvent event) {
        MinecraftServer server = event.getServer();
        AssistantService service = SERVICES.remove(server);
        Path usageFile = USAGE_FILES.remove(server);
        if (service != null) {
            service.approvals().denyAll("Servidor encerrado");
            if (usageFile != null) {
                com.minecopilot.ai.usage.UsagePersistence.save(service.usage(), usageFile);
            }
            try {
                service.memory().close();
            } catch (Exception e) {
                MineCopilot.LOGGER.warn("Falha ao fechar memoria", e);
            }
        }
        ExecutorService executor = EXECUTORS.remove(server);
        if (executor != null) executor.shutdownNow();
        SERVICE_INDEXERS.remove(server);
    }

    @SubscribeEvent
    public void onPlayerLoggedOut(net.neoforged.neoforge.event.entity.player.PlayerEvent.PlayerLoggedOutEvent event) {
        if (!(event.getEntity() instanceof net.minecraft.server.level.ServerPlayer player)) return;
        AssistantService service = SERVICES.get(player.getServer());
        if (service != null) service.onPlayerLeft(player);
    }

    @SubscribeEvent
    public void onTick(ServerTickEvent.Post event) {
        MinecraftServer server = event.getServer();
        AssistantService service = SERVICES.get(server);
        if (service != null) {
            service.tickAutonomy();
            Path usageFile = USAGE_FILES.get(server);
            if (usageFile != null) {
                com.minecopilot.ai.usage.UsagePersistence.saveIfDue(service.usage(), usageFile);
            }
        }
    }

    /** SQLite quando disponivel; JSON como fallback transparente. */
    private static MemoryStore openMemory(Path dataDir) {
        try {
            Files.createDirectories(dataDir);
            SqliteMemoryStore sqlite = new SqliteMemoryStore(dataDir.resolve("memory.db"));
            sqlite.initialize();
            MineCopilot.LOGGER.info("Memoria SQLite inicializada");
            return sqlite;
        } catch (Throwable e) {
            MineCopilot.LOGGER.warn("SQLite indisponivel ({}); usando memoria JSON", e.getMessage());
            try {
                JsonMemoryStore json = new JsonMemoryStore(dataDir.resolve("memory.json"));
                json.initialize();
                return json;
            } catch (Exception ex) {
                throw new IllegalStateException("Nenhum armazenamento de memoria disponivel", ex);
            }
        }
    }
}
