package com.minecopilot.config;

import net.neoforged.neoforge.common.ModConfigSpec;

/**
 * Configuracao do subsistema de IA (lado comum).
 *
 * <p>Nenhuma API Key fica aqui: credenciais sao guardadas pelo
 * {@code SecretStore} em arquivo local protegido.</p>
 */
public final class AiConfig {
    public static final ModConfigSpec SPEC;

    private static final ModConfigSpec.ConfigValue<String> DEFAULT_PROVIDER;
    private static final ModConfigSpec.ConfigValue<String> COSMOS_ENDPOINT;
    private static final ModConfigSpec.ConfigValue<String> COSMOS_MODEL;
    private static final ModConfigSpec.ConfigValue<String> OPENAI_ENDPOINT;
    private static final ModConfigSpec.ConfigValue<String> OPENAI_MODEL;
    private static final ModConfigSpec.ConfigValue<String> GEMINI_ENDPOINT;
    private static final ModConfigSpec.ConfigValue<String> GEMINI_MODEL;
    private static final ModConfigSpec.ConfigValue<String> ANTHROPIC_ENDPOINT;
    private static final ModConfigSpec.ConfigValue<String> ANTHROPIC_MODEL;
    private static final ModConfigSpec.ConfigValue<String> CUSTOM_ENDPOINT;
    private static final ModConfigSpec.ConfigValue<String> CUSTOM_MODEL;
    private static final ModConfigSpec.DoubleValue TEMPERATURE;
    private static final ModConfigSpec.IntValue MAX_TOKENS;
    private static final ModConfigSpec.IntValue TIMEOUT_SECONDS;
    private static final ModConfigSpec.IntValue MAX_TOOL_ITERATIONS;
    private static final ModConfigSpec.ConfigValue<String> MAX_PERMISSION;
    private static final ModConfigSpec.BooleanValue ENABLE_TOOLS;
    private static final ModConfigSpec.BooleanValue ENABLE_CACHE;
    private static final ModConfigSpec.IntValue CACHE_TTL_MINUTES;
    private static final ModConfigSpec.IntValue CACHE_MAX_ENTRIES;
    private static final ModConfigSpec.IntValue REQUESTS_PER_MINUTE;
    private static final ModConfigSpec.IntValue DAILY_TOKEN_BUDGET;
    private static final ModConfigSpec.ConfigValue<String> SUMMARY_MODEL;
    private static final ModConfigSpec.ConfigValue<String> TOOLS_MODEL;
    private static final ModConfigSpec.IntValue HISTORY_MAX_MESSAGES;

    static {
        ModConfigSpec.Builder builder = new ModConfigSpec.Builder();

        builder.comment("Configuracoes gerais do assistente").push("general");
        DEFAULT_PROVIDER = builder
                .comment("Provedor usado por padrao: cosmospro, openai, gemini, anthropic ou openai_compatible")
                .define("defaultProvider", "cosmospro");
        TEMPERATURE = builder.comment("Temperatura (0-2)")
                .defineInRange("temperature", 0.7, 0.0, 2.0);
        MAX_TOKENS = builder.comment("Limite de tokens por resposta")
                .defineInRange("maxTokens", 1024, 64, 32768);
        TIMEOUT_SECONDS = builder.comment("Timeout de cada requisicao em segundos")
                .defineInRange("timeoutSeconds", 60, 5, 600);
        HISTORY_MAX_MESSAGES = builder.comment("Numero maximo de mensagens mantidas no contexto enviado a IA")
                .defineInRange("historyMaxMessages", 24, 2, 200);
        builder.pop();

        builder.comment("Modelos por tarefa: permite usar modelos diferentes para conversa, resumo e ferramentas")
                .push("taskModels");
        SUMMARY_MODEL = builder.comment("Modelo para resumir/compactar historico (vazio = modelo do provedor padrao)")
                .define("summary", "");
        TOOLS_MODEL = builder.comment("Modelo para raciocinio com ferramentas (vazio = modelo do provedor padrao)")
                .define("tools", "");
        builder.pop();

        builder.comment("Endpoints e modelos por provedor (a API Key e configurada separadamente, in-game)")
                .push("providers");
        builder.push("cosmospro");
        COSMOS_ENDPOINT = builder.comment("Endpoint da API do Cosmos Pro (vazio = padrao do provedor)")
                .define("endpoint", "");
        COSMOS_MODEL = builder.define("model", "");
        builder.pop();
        builder.push("openai");
        OPENAI_ENDPOINT = builder.define("endpoint", "https://api.openai.com/v1");
        OPENAI_MODEL = builder.define("model", "gpt-4o-mini");
        builder.pop();
        builder.push("gemini");
        GEMINI_ENDPOINT = builder.define("endpoint", "https://generativelanguage.googleapis.com/v1beta");
        GEMINI_MODEL = builder.define("model", "gemini-2.0-flash");
        builder.pop();
        builder.push("anthropic");
        ANTHROPIC_ENDPOINT = builder.define("endpoint", "https://api.anthropic.com/v1");
        ANTHROPIC_MODEL = builder.define("model", "claude-sonnet-4-5");
        builder.pop();
        builder.push("openai_compatible");
        CUSTOM_ENDPOINT = builder.comment("Endpoint de qualquer API compativel com OpenAI (Ollama, LM Studio, vLLM...)")
                .define("endpoint", "http://localhost:11434/v1");
        CUSTOM_MODEL = builder.define("model", "llama3.1");
        builder.pop();
        builder.pop();

        builder.comment("Controle de custo e limite").push("limits");
        REQUESTS_PER_MINUTE = builder.comment("Maximo de requisicoes por minuto (0 = sem limite)")
                .defineInRange("requestsPerMinute", 30, 0, 600);
        DAILY_TOKEN_BUDGET = builder.comment("Orcamento diario de tokens (0 = sem limite)")
                .defineInRange("dailyTokenBudget", 0, 0, 100_000_000);
        builder.pop();

        builder.comment("Cache de respostas").push("cache");
        ENABLE_CACHE = builder.define("enabled", true);
        CACHE_TTL_MINUTES = builder.defineInRange("ttlMinutes", 30, 1, 10080);
        CACHE_MAX_ENTRIES = builder.defineInRange("maxEntries", 256, 8, 10000);
        builder.pop();

        builder.comment("Ferramentas executaveis pela IA").push("tools");
        ENABLE_TOOLS = builder.comment("Permite que a IA solicite ferramentas do jogo")
                .define("enabled", true);
        MAX_TOOL_ITERATIONS = builder.comment("Maximo de etapas de ferramentas por pergunta")
                .defineInRange("maxIterations", 6, 1, 20);
        MAX_PERMISSION = builder.comment(
                        "Nivel maximo que a IA pode solicitar: read, suggest, act, world_modify ou dangerous.",
                        "world_modify e dangerous sempre pedem confirmacao do jogador antes de executar.")
                .define("maxPermission", "world_modify");
        builder.pop();

        SPEC = builder.build();
    }

    private AiConfig() {}

    public static String defaultProvider() { return DEFAULT_PROVIDER.get(); }
    public static double temperature() { return TEMPERATURE.get(); }
    public static int maxTokens() { return MAX_TOKENS.get(); }
    public static int timeoutSeconds() { return TIMEOUT_SECONDS.get(); }
    public static int historyMaxMessages() { return HISTORY_MAX_MESSAGES.get(); }
    public static String summaryModel() { return SUMMARY_MODEL.get(); }
    public static String toolsModel() { return TOOLS_MODEL.get(); }
    public static boolean toolsEnabled() { return ENABLE_TOOLS.get(); }
    public static int maxToolIterations() { return MAX_TOOL_ITERATIONS.get(); }

    /** Teto de permissao pedido pela IA; valores invalidos caem em ACT. */
    public static com.minecopilot.security.PermissionLevel maxPermission() {
        return switch (MAX_PERMISSION.get().toLowerCase(java.util.Locale.ROOT).trim()) {
            case "read" -> com.minecopilot.security.PermissionLevel.READ;
            case "suggest" -> com.minecopilot.security.PermissionLevel.SUGGEST;
            case "world_modify", "worldmodify", "world" -> com.minecopilot.security.PermissionLevel.WORLD_MODIFY;
            case "dangerous" -> com.minecopilot.security.PermissionLevel.DANGEROUS;
            default -> com.minecopilot.security.PermissionLevel.ACT;
        };
    }
    public static boolean cacheEnabled() { return ENABLE_CACHE.get(); }
    public static int cacheTtlMinutes() { return CACHE_TTL_MINUTES.get(); }
    public static int cacheMaxEntries() { return CACHE_MAX_ENTRIES.get(); }
    public static int requestsPerMinute() { return REQUESTS_PER_MINUTE.get(); }
    public static int dailyTokenBudget() { return DAILY_TOKEN_BUDGET.get(); }

    public static String endpointFor(String providerId) {
        return switch (providerId) {
            case "cosmospro" -> COSMOS_ENDPOINT.get();
            case "openai" -> OPENAI_ENDPOINT.get();
            case "gemini" -> GEMINI_ENDPOINT.get();
            case "anthropic" -> ANTHROPIC_ENDPOINT.get();
            case "openai_compatible" -> CUSTOM_ENDPOINT.get();
            default -> "";
        };
    }

    public static String modelFor(String providerId) {
        return switch (providerId) {
            case "cosmospro" -> COSMOS_MODEL.get();
            case "openai" -> OPENAI_MODEL.get();
            case "gemini" -> GEMINI_MODEL.get();
            case "anthropic" -> ANTHROPIC_MODEL.get();
            case "openai_compatible" -> CUSTOM_MODEL.get();
            default -> "";
        };
    }

    // --- Alteracoes em tempo de execucao (tela de configuracao in-game) -----
    //
    // Os metodos abaixo apenas alteram o valor em memoria; quem grava o TOML
    // em disco e persist(). A tela in-game chama os dois fora da thread do
    // servidor para nao bloquear o tick.

    /** Troca o provedor padrao (sem gravar em disco). */
    public static void setDefaultProvider(String providerId) {
        if (providerId == null || providerId.isBlank()) return;
        DEFAULT_PROVIDER.set(providerId.trim().toLowerCase(java.util.Locale.ROOT));
    }

    /** Ajusta o endpoint de um provedor (sem gravar em disco). */
    public static void setEndpoint(String providerId, String endpoint) {
        ModConfigSpec.ConfigValue<String> value = endpointValue(providerId);
        if (value != null) value.set(endpoint == null ? "" : endpoint.trim());
    }

    /** Ajusta o modelo de um provedor (sem gravar em disco). */
    public static void setModel(String providerId, String model) {
        ModConfigSpec.ConfigValue<String> value = modelValue(providerId);
        if (value != null) value.set(model == null ? "" : model.trim());
    }

    /** Grava o TOML em disco com as alteracoes feitas em memoria. */
    public static void persist() {
        if (SPEC.isLoaded()) SPEC.save();
    }

    private static ModConfigSpec.ConfigValue<String> endpointValue(String providerId) {
        return switch (providerId == null ? "" : providerId.toLowerCase(java.util.Locale.ROOT)) {
            case "cosmospro" -> COSMOS_ENDPOINT;
            case "openai" -> OPENAI_ENDPOINT;
            case "gemini" -> GEMINI_ENDPOINT;
            case "anthropic" -> ANTHROPIC_ENDPOINT;
            case "openai_compatible" -> CUSTOM_ENDPOINT;
            default -> null;
        };
    }

    private static ModConfigSpec.ConfigValue<String> modelValue(String providerId) {
        return switch (providerId == null ? "" : providerId.toLowerCase(java.util.Locale.ROOT)) {
            case "cosmospro" -> COSMOS_MODEL;
            case "openai" -> OPENAI_MODEL;
            case "gemini" -> GEMINI_MODEL;
            case "anthropic" -> ANTHROPIC_MODEL;
            case "openai_compatible" -> CUSTOM_MODEL;
            default -> null;
        };
    }
}
