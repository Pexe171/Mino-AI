package com.minecopilot.provider.cosmos;

import com.minecopilot.provider.ProviderSettings;
import com.minecopilot.provider.anthropic.AnthropicProvider;
import com.minecopilot.provider.http.HttpTransport;

/**
 * Provedor Cosmos Pro.
 *
 * <p>O endpoint e o modelo sao sempre lidos da configuracao do usuario; nada
 * fica fixo no codigo. A API do Cosmos Pro fala o formato da Messages API
 * (Anthropic), entao herda de {@link AnthropicProvider} trocando apenas a
 * identidade e o cabecalho de autenticacao (Bearer).</p>
 */
public final class CosmosProProvider extends AnthropicProvider {
    public static final String ID = "cosmospro";

    public CosmosProProvider(ProviderSettings settings, HttpTransport transport) {
        super(ID, "Cosmos Pro", settings, transport, "", "", true);
    }
}
