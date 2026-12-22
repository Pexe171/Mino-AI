package com.minecopilot.client;

import com.minecopilot.util.Json;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Cofre de credenciais no cliente (chaves de voz e de pesquisa).
 *
 * <p>Mesmo formato do cofre do servidor; o arquivo fica no diretorio de
 * configuracao do jogador e nunca e enviado pela rede nem incluido nos
 * pacotes de distribuicao.</p>
 */
public final class ClientSecrets {
    private static final Map<String, String> VALUES = new ConcurrentHashMap<>();
    private static volatile boolean loaded;

    private ClientSecrets() {}

    private static Path file() {
        return net.neoforged.fml.loading.FMLPaths.CONFIGDIR.get().resolve("minecopilot-secrets-client.json");
    }

    private static synchronized void loadIfNeeded() {
        if (loaded) return;
        loaded = true;
        Path path = file();
        if (!Files.exists(path)) return;
        try {
            var root = Json.parseObject(Files.readString(path));
            root.entrySet().forEach(e -> {
                if (e.getValue().isJsonPrimitive()) VALUES.put(e.getKey(), e.getValue().getAsString());
            });
        } catch (IOException | RuntimeException ignored) {
            // arquivo corrompido: comeca vazio
        }
    }

    public static String get(String key) {
        loadIfNeeded();
        return VALUES.getOrDefault(key, "");
    }

    public static synchronized void put(String key, String value) {
        loadIfNeeded();
        if (value == null || value.isBlank()) VALUES.remove(key);
        else VALUES.put(key, value.trim());
        save();
    }

    private static void save() {
        try {
            Path path = file();
            Files.createDirectories(path.getParent());
            Files.writeString(path, Json.PRETTY.toJson(VALUES));
        } catch (IOException e) {
            throw new IllegalStateException("Falha ao salvar credenciais do cliente", e);
        }
    }

    /** Resumo seguro para exibicao/log. */
    public static Map<String, String> describe() {
        loadIfNeeded();
        Map<String, String> out = new java.util.LinkedHashMap<>();
        VALUES.forEach((k, v) -> out.put(k, com.minecopilot.util.Hashes.maskSecret(v)));
        return out;
    }
}
