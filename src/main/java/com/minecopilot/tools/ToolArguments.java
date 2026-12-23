package com.minecopilot.tools;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.minecopilot.util.Json;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Validacao de argumentos contra o subconjunto de JSON Schema usado pelas
 * ferramentas ({@code type}, {@code properties}, {@code required},
 * {@code enum}, {@code minimum}/{@code maximum}, {@code items}).
 */
public final class ToolArguments {
    private ToolArguments() {}

    public static Map<String, Object> validate(String schemaJson, String argumentsJson)
            throws ToolValidationException {
        JsonObject schema;
        JsonObject args;
        try {
            schema = Json.parseObject(schemaJson);
        } catch (RuntimeException e) {
            throw new ToolValidationException("Schema da ferramenta invalido");
        }
        try {
            args = argumentsJson == null || argumentsJson.isBlank()
                    ? new JsonObject() : Json.parseObject(argumentsJson);
        } catch (RuntimeException e) {
            throw new ToolValidationException("Argumentos nao sao um objeto JSON valido");
        }

        JsonObject properties = schema.has("properties")
                ? schema.getAsJsonObject("properties") : new JsonObject();

        // Campos obrigatorios
        if (schema.has("required")) {
            for (JsonElement required : schema.getAsJsonArray("required")) {
                String name = required.getAsString();
                if (!args.has(name) || args.get(name).isJsonNull()) {
                    throw new ToolValidationException("Parametro obrigatorio ausente: " + name);
                }
            }
        }

        Map<String, Object> out = new HashMap<>();
        for (Map.Entry<String, JsonElement> entry : args.entrySet()) {
            String name = entry.getKey();
            JsonElement value = entry.getValue();
            if (!properties.has(name)) {
                throw new ToolValidationException("Parametro desconhecido: " + name);
            }
            JsonObject spec = properties.getAsJsonObject(name);
            String type = Json.str(spec, "type", "string");
            out.put(name, check(name, type, spec, value));
        }
        return out;
    }

    private static Object check(String name, String type, JsonObject spec, JsonElement value)
            throws ToolValidationException {
        switch (type) {
            case "string" -> {
                if (!value.isJsonPrimitive() || !value.getAsJsonPrimitive().isString()) {
                    throw new ToolValidationException("Parametro " + name + " deve ser texto");
                }
                String s = value.getAsString();
                if (spec.has("enum")) {
                    List<String> allowed = new ArrayList<>();
                    for (JsonElement e : spec.getAsJsonArray("enum")) allowed.add(e.getAsString());
                    if (!allowed.contains(s)) {
                        throw new ToolValidationException("Parametro " + name + " deve ser um de " + allowed);
                    }
                }
                return s;
            }
            case "integer" -> {
                if (!value.isJsonPrimitive() || !value.getAsJsonPrimitive().isNumber()) {
                    throw new ToolValidationException("Parametro " + name + " deve ser um numero inteiro");
                }
                int i;
                try {
                    i = value.getAsBigDecimal().intValueExact();
                } catch (ArithmeticException | NumberFormatException e) {
                    throw new ToolValidationException("Inteiro inválido: " + name);
                }
                checkRange(name, spec, i);
                return i;
            }
            case "number" -> {
                if (!value.isJsonPrimitive() || !value.getAsJsonPrimitive().isNumber()) {
                    throw new ToolValidationException("Parametro " + name + " deve ser um numero");
                }
                double d = value.getAsDouble();
                checkRange(name, spec, d);
                return d;
            }
            case "boolean" -> {
                if (!value.isJsonPrimitive() || !value.getAsJsonPrimitive().isBoolean()) {
                    throw new ToolValidationException("Parametro " + name + " deve ser booleano");
                }
                return value.getAsBoolean();
            }
            case "array" -> {
                if (!value.isJsonArray()) {
                    throw new ToolValidationException("Parametro " + name + " deve ser uma lista");
                }
                JsonArray array = value.getAsJsonArray();
                List<Object> list = new ArrayList<>();
                if (spec.has("items")) {
                    JsonObject items = spec.getAsJsonObject("items");
                    for (JsonElement item : array) {
                        list.add(check(name + "[]", Json.str(items, "type", "string"), items, item));
                    }
                } else {
                    for (JsonElement item : array) list.add(item.getAsString());
                }
                return list;
            }
            default -> {
                return value.isJsonPrimitive() ? value.getAsString() : value.toString();
            }
        }
    }

    private static void checkRange(String name, JsonObject spec, double value) throws ToolValidationException {
        if (spec.has("minimum") && value < spec.get("minimum").getAsDouble()) {
            throw new ToolValidationException("Parametro " + name + " abaixo do minimo");
        }
        if (spec.has("maximum") && value > spec.get("maximum").getAsDouble()) {
            throw new ToolValidationException("Parametro " + name + " acima do maximo");
        }
    }
}
