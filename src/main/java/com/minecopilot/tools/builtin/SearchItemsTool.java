package com.minecopilot.tools.builtin;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.minecopilot.game.GameLookup;
import com.minecopilot.security.PermissionLevel;
import com.minecopilot.tools.CopilotTool;
import com.minecopilot.tools.ToolContext;
import com.minecopilot.tools.ToolResult;
import com.minecopilot.util.Json;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.Item;

import java.util.List;
import java.util.Map;

/** Procura itens do modpack por nome ou id. */
public final class SearchItemsTool implements CopilotTool {
    @Override
    public String name() {
        return "search_items";
    }

    @Override
    public String description() {
        return "Procura itens instalados no modpack pelo nome em portugues/ingles ou pelo id "
                + "(ex.: 'cobalto', 'pixelmon:pokeball'). Retorna id, nome e mod de origem.";
    }

    @Override
    public String parametersSchema() {
        return """
                {"type":"object","properties":{
                  "consulta":{"type":"string","description":"Texto a procurar"},
                  "limite":{"type":"integer","description":"Maximo de resultados (1-40)","minimum":1,"maximum":40}
                },"required":["consulta"]}
                """;
    }

    @Override
    public PermissionLevel permission() {
        return PermissionLevel.READ;
    }

    @Override
    public ToolResult execute(ToolContext context, Map<String, Object> arguments) {
        String query = String.valueOf(arguments.getOrDefault("consulta", ""));
        int limit = arguments.get("limite") instanceof Integer i ? i : 15;
        List<Item> items = GameLookup.searchItems(query, limit);
        if (items.isEmpty()) {
            return ToolResult.ok("Nenhum item encontrado para '" + query + "'",
                    "{\"encontrados\":[]}");
        }
        JsonArray array = new JsonArray();
        for (Item item : items) {
            JsonObject o = Json.object();
            o.addProperty("id", GameLookup.itemId(item));
            o.addProperty("nome", GameLookup.itemName(item));
            o.addProperty("mod", BuiltInRegistries.ITEM.getKey(item).getNamespace());
            array.add(o);
        }
        JsonObject data = Json.object();
        data.add("encontrados", array);
        return ToolResult.ok(items.size() + " item(ns) encontrado(s)", Json.toJson(data));
    }
}
