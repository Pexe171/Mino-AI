package com.minecopilot.provider.cosmos;

import com.minecopilot.provider.ProviderSettings;
import com.minecopilot.provider.http.HttpTransport;
import com.minecopilot.provider.openai.OpenAiCompatibleProvider;

/**
 * Provedor Cosmos Pro.
 *
 * <p>O endpoint e o modelo sao sempre lidos da configuracao do usuario; nada
 * fica fixo no codigo. Enquanto as credenciais oficiais nao forem fornecidas,
 * o provedor se comporta como qualquer endpoint compativel com OpenAI e
 * informa claramente quando faltar configuracao.</p>
 */
public final class CosmosProProvider extends OpenAiCompatibleProvider {
    public static final String ID = "cosmospro";

    public CosmosProProvider(ProviderSettings settings, HttpTransport transport) {
        super(ID, "Cosmos Pro", settings, transport, "https://api.cosmos.local/v1");
    }
}
