package com.minecopilot.security;

/**
 * Higiene dos dados digitados na tela de configuracao do provedor.
 *
 * <p>Chaves coladas costumam vir com quebras de linha e espacos; endpoints as
 * vezes vem com espaco no final. A limpeza e feita no cliente (antes de enviar)
 * e repetida no servidor (nunca confiar no cliente).</p>
 */
public final class ProviderConfigInput {
    public static final int MAX_KEY_LENGTH = 4096;
    public static final int MAX_ENDPOINT_LENGTH = 512;
    public static final int MAX_MODEL_LENGTH = 256;
    public static final int MAX_PROVIDER_ID_LENGTH = 64;

    private ProviderConfigInput() {}

    /**
     * Remove espacos nas pontas e quebras de linha/tabulacoes internas.
     *
     * <p>Espacos no meio sao preservados: uma chave valida pode, em tese,
     * conter espaco, mas nunca quebra de linha (que so aparece ao colar texto
     * em varias linhas).</p>
     */
    public static String cleanKey(String raw) {
        if (raw == null) return "";
        return raw.replace("\r", "").replace("\n", "").replace("\t", "").trim();
    }

    public static String cleanEndpoint(String raw) {
        return raw == null ? "" : raw.trim();
    }

    public static String cleanModel(String raw) {
        return raw == null ? "" : raw.trim();
    }

    /** Id do provedor normalizado (minusculo, sem espacos). */
    public static String cleanProviderId(String raw) {
        return raw == null ? "" : raw.trim().toLowerCase(java.util.Locale.ROOT);
    }

    public static boolean tooLong(String value, int max) {
        return value != null && value.length() > max;
    }
}
