package com.minecopilot.provider;

import com.minecopilot.provider.http.HttpTransport;
import com.minecopilot.provider.anthropic.AnthropicProvider;
import com.minecopilot.provider.cosmos.CosmosProProvider;
import com.minecopilot.provider.gemini.GeminiProvider;
import com.minecopilot.provider.openai.OpenAiCompatibleProvider;
import com.minecopilot.provider.openai.OpenAiProvider;

import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.function.BiFunction;

/**
 * Registro de fabricas de provedores.
 *
 * <p>Novos provedores se registram aqui (ou via {@link #register}) sem alterar
 * o restante do codigo. Nenhum provedor e obrigatorio.</p>
 */
public final class ProviderRegistry {
    private static final Map<String, ProviderEntry> ENTRIES = new LinkedHashMap<>();

    static {
        register(new ProviderEntry("cosmospro", "Cosmos Pro", true,
                (settings, transport) -> new CosmosProProvider(settings, transport)));
        register(new ProviderEntry("openai", "OpenAI", true,
                (settings, transport) -> new OpenAiProvider(settings, transport)));
        register(new ProviderEntry("gemini", "Google Gemini", true,
                (settings, transport) -> new GeminiProvider(settings, transport)));
        register(new ProviderEntry("anthropic", "Anthropic Claude", true,
                (settings, transport) -> new AnthropicProvider(settings, transport)));
        register(new ProviderEntry("openai_compatible", "API compativel com OpenAI", true,
                (settings, transport) -> new OpenAiCompatibleProvider(
                        "openai_compatible", "API compativel com OpenAI", settings, transport,
                        "http://localhost:11434/v1")));
    }

    private ProviderRegistry() {}

    public static synchronized void register(ProviderEntry entry) {
        ENTRIES.put(entry.id().toLowerCase(Locale.ROOT), entry);
    }

    public static Map<String, ProviderEntry> all() {
        return Map.copyOf(ENTRIES);
    }

    public static ProviderEntry get(String id) {
        return ENTRIES.get(id == null ? "" : id.toLowerCase(Locale.ROOT));
    }

    public static AiProvider create(ProviderSettings settings, HttpTransport transport) {
        ProviderEntry entry = get(settings.providerId());
        if (entry == null) {
            throw new IllegalArgumentException("Provedor desconhecido: " + settings.providerId());
        }
        return entry.factory().apply(settings, transport);
    }

    public record ProviderEntry(String id, String displayName, boolean builtIn,
                                BiFunction<ProviderSettings, HttpTransport, AiProvider> factory) {}
}
