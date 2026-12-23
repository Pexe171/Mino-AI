package com.minecopilot.util;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import java.util.ArrayList;
import java.util.List;

/** Utilitarios de JSON compartilhados por provedores, config e memoria. */
public final class Json {
    public static final Gson PRETTY = new GsonBuilder().setPrettyPrinting().create();
    public static final Gson COMPACT = new Gson();

    private Json() {}

    public static JsonObject parseObject(String text) {
        JsonElement element = JsonParser.parseString(text);
        if (!element.isJsonObject()) throw new IllegalArgumentException("JSON nao e um objeto");
        return element.getAsJsonObject();
    }

    public static JsonElement parse(String text) {
        return JsonParser.parseString(text);
    }

    public static String toJson(JsonElement element) {
        return COMPACT.toJson(element);
    }

    public static String pretty(JsonElement element) {
        return PRETTY.toJson(element);
    }

    public static String str(JsonObject object, String key, String fallback) {
        JsonElement e = object.get(key);
        return e == null || e.isJsonNull() ? fallback : e.getAsString();
    }

    /**
     * Le um campo que pode vir como string JSON ou como objeto/array JSON.
     *
     * <p>Algumas APIs (e modelos) devolvem os argumentos de ferramenta como
     * objeto em vez de string; ambos os formatos sao normalizados para texto.</p>
     */
    public static String jsonish(JsonObject object, String key, String fallback) {
        JsonElement e = object.get(key);
        if (e == null || e.isJsonNull()) return fallback;
        if (e.isJsonPrimitive()) return e.getAsString();
        return COMPACT.toJson(e);
    }

    public static int integer(JsonObject object, String key, int fallback) {
        JsonElement e = object.get(key);
        return e == null || e.isJsonNull() ? fallback : e.getAsInt();
    }

    public static double number(JsonObject object, String key, double fallback) {
        JsonElement e = object.get(key);
        return e == null || e.isJsonNull() ? fallback : e.getAsDouble();
    }

    public static List<String> stringList(JsonObject object, String key) {
        List<String> out = new ArrayList<>();
        JsonElement e = object.get(key);
        if (e != null && e.isJsonArray()) {
            JsonArray array = e.getAsJsonArray();
            for (JsonElement item : array) {
                if (!item.isJsonNull()) out.add(item.getAsString());
            }
        }
        return out;
    }

    public static JsonObject object() {
        return new JsonObject();
    }
}
