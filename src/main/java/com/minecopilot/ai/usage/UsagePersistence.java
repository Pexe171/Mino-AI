package com.minecopilot.ai.usage;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.minecopilot.MineCopilot;
import com.minecopilot.util.Json;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

/**
 * Persistencia do historico de consumo em JSON.
 *
 * <p>Grava no maximo uma vez por minuto e apenas os campos necessarios para
 * relatorios de custo (provedor, modelo, tokens, custo, data). Nunca grava
 * prompts, respostas ou chaves.</p>
 */
public final class UsagePersistence {
    private static long lastSave;
    private static final long MIN_INTERVAL_MILLIS = 60_000;

    private UsagePersistence() {}

    public static void saveIfDue(UsageTracker tracker, Path file) {
        long now = System.currentTimeMillis();
        if (now - lastSave < MIN_INTERVAL_MILLIS) return;
        lastSave = now;
        save(tracker, file);
    }

    /** Salva imediatamente (chamado ao parar o servidor). */
    public static void save(UsageTracker tracker, Path file) {
        try {
            Files.createDirectories(file.getParent());
            JsonObject root = Json.object();
            root.addProperty("versao", 1);
            root.addProperty("salvoEm", Instant.now().toString());
            JsonArray entries = new JsonArray();
            for (UsageTracker.Entry entry : tracker.recent(2000)) {
                JsonObject o = Json.object();
                o.addProperty("provedor", entry.providerId());
                o.addProperty("modelo", entry.model());
                o.addProperty("entrada", entry.inputTokens());
                o.addProperty("saida", entry.outputTokens());
                o.addProperty("custo", entry.costUsd());
                o.addProperty("cache", entry.cached());
                o.addProperty("em", entry.at().toString());
                entries.add(o);
            }
            root.add("requisicoes", entries);
            Files.writeString(file, Json.PRETTY.toJson(root));
        } catch (IOException e) {
            MineCopilot.LOGGER.warn("Falha ao salvar historico de consumo: {}", e.getMessage());
        }
    }

    /** Carrega o historico salvo (lista vazia se nao existir ou estiver corrompido). */
    public static List<UsageTracker.Entry> load(Path file) {
        List<UsageTracker.Entry> out = new ArrayList<>();
        if (!Files.exists(file)) return out;
        try {
            JsonObject root = Json.parseObject(Files.readString(file));
            if (!root.has("requisicoes")) return out;
            for (var element : root.getAsJsonArray("requisicoes")) {
                JsonObject o = element.getAsJsonObject();
                out.add(new UsageTracker.Entry(
                        Json.str(o, "provedor", ""),
                        Json.str(o, "modelo", ""),
                        Json.integer(o, "entrada", 0),
                        Json.integer(o, "saida", 0),
                        Json.number(o, "custo", 0),
                        o.has("cache") && o.get("cache").getAsBoolean(),
                        Instant.parse(Json.str(o, "em", Instant.now().toString()))));
            }
        } catch (IOException | RuntimeException e) {
            MineCopilot.LOGGER.warn("Historico de consumo ilegivel; comecando do zero: {}", e.getMessage());
        }
        return out;
    }
}
