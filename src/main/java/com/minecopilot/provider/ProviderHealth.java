package com.minecopilot.provider;

import java.util.List;

/** Resultado de um teste de conexao com um provedor. */
public record ProviderHealth(boolean ok, String message, List<String> models) {
    public ProviderHealth {
        models = models == null ? List.of() : List.copyOf(models);
    }

    public static ProviderHealth ok(String message) {
        return new ProviderHealth(true, message, List.of());
    }

    public static ProviderHealth ok(String message, List<String> models) {
        return new ProviderHealth(true, message, models);
    }

    public static ProviderHealth fail(String message) {
        return new ProviderHealth(false, message, List.of());
    }
}
