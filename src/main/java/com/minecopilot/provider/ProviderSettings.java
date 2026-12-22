package com.minecopilot.provider;

/** Configuracao efetiva de um provedor em um dado momento. */
public record ProviderSettings(
        String providerId,
        String endpoint,
        String apiKey,
        String model,
        double temperature,
        int maxTokens,
        int timeoutSeconds,
        boolean isDefault
) {
    public ProviderSettings {
        providerId = providerId == null ? "" : providerId;
        endpoint = endpoint == null ? "" : endpoint;
        apiKey = apiKey == null ? "" : apiKey;
        model = model == null ? "" : model;
        if (temperature < 0) temperature = 0;
        if (temperature > 2) temperature = 2;
        if (maxTokens <= 0) maxTokens = 1024;
        if (timeoutSeconds <= 0) timeoutSeconds = 60;
    }

    public boolean hasApiKey() {
        return !apiKey.isBlank();
    }

    public boolean hasEndpoint() {
        return !endpoint.isBlank();
    }

    /** Copia com a chave mascarada, para exibicao e logs. */
    public String maskedApiKey() {
        return mask(apiKey);
    }

    public static String mask(String secret) {
        if (secret == null || secret.isBlank()) return "";
        String s = secret.trim();
        if (s.length() <= 8) return "****";
        return s.substring(0, 3) + "…" + s.substring(s.length() - 4);
    }
}
