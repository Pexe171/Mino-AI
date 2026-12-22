package com.minecopilot.client;

import com.minecopilot.config.AiConfig;

/**
 * Configuracoes acessiveis no cliente: modelo e provedor em uso, limites e
 * status do cachimbo de voz.
 *
 * <p>A tela completa de configuracao do NeoForge cobre os arquivos TOML; esta
 * classe oferece um resumo legivel para o jogador e para o agente.
 */
public final class ClientSettingsView {
    private ClientSettingsView() {}

    public static String summary() {
        StringBuilder sb = new StringBuilder();
        sb.append("Provedor padrao: ").append(AiConfig.defaultProvider()).append('\n');
        sb.append("Modelo: ").append(AiConfig.modelFor(AiConfig.defaultProvider())).append('\n');
        sb.append("Temperatura: ").append(AiConfig.temperature()).append('\n');
        sb.append("Max tokens: ").append(AiConfig.maxTokens()).append('\n');
        sb.append("Timeout: ").append(AiConfig.timeoutSeconds()).append("s\n");
        sb.append("Ferramentas: ").append(AiConfig.toolsEnabled() ? "ativas" : "desativadas").append('\n');
        sb.append("Cache: ").append(AiConfig.cacheEnabled() ? "ativo" : "desativado").append('\n');
        sb.append("Voz: ").append(com.minecopilot.config.VoiceConfig.enabled() ? "ativa" : "desativada");
        return sb.toString();
    }
}
