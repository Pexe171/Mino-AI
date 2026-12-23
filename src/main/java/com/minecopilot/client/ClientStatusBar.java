package com.minecopilot.client;

/**
 * Resumo curto de consumo exibido na tela do chat.
 *
 * <p>Apenas exibe o que o servidor informou (provedor ativo, requisicoes,
 * tokens e custo). O cliente nunca calcula custo por conta propria nem guarda
 * chaves.
 */
public final class ClientStatusBar {
    private static volatile String metrics = "";

    private ClientStatusBar() {}

    public static void setMetrics(String text) {
        metrics = text == null ? "" : text;
    }

    public static void clear() {
        metrics = "";
    }

    public static String label() {
        return metrics;
    }
}
