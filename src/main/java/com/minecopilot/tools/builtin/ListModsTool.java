package com.minecopilot.tools.builtin;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.minecopilot.knowledge.ModInfo;
import com.minecopilot.security.PermissionLevel;
import com.minecopilot.tools.CopilotTool;
import com.minecopilot.tools.ToolContext;
import com.minecopilot.tools.ToolResult;
import com.minecopilot.util.Json;

import java.util.List;
import java.util.Map;
import java.util.function.Supplier;

/** Lista os mods instalados no modpack, com versoes. */
public final class ListModsTool implements CopilotTool {
    private final Supplier<List<ModInfo>> modsSupplier;

    public ListModsTool(Supplier<List<ModInfo>> modsSupplier) {
        this.modsSupplier = modsSupplier;
    }

    @Override
    public String name() {
        return "list_mods";
    }

    @Override
    public String description() {
        return "Lista os mods instalados (id, nome, versao). Use quando o jogador perguntar "
                + "'tenho o mod X?' ou para saber de onde vem um sistema (energia, magia, pokemons...).";
    }

    @Override
    public String parametersSchema() {
        return "{\"type\":\"object\",\"properties\":{}}";
    }

    @Override
    public PermissionLevel permission() {
        return PermissionLevel.READ;
    }

    @Override
    public ToolResult execute(ToolContext context, Map<String, Object> arguments) {
        List<ModInfo> mods = modsSupplier.get();
        if (mods.isEmpty()) {
            return ToolResult.ok("Indexacao ainda em andamento", "{\"mods\":[],\"total\":0}");
        }
        JsonArray array = new JsonArray();
        for (ModInfo mod : mods) {
            JsonObject o = Json.object();
            o.addProperty("id", mod.modId());
            o.addProperty("nome", mod.name());
            o.addProperty("versao", mod.version());
            array.add(o);
        }
        JsonObject data = Json.object();
        data.addProperty("total", mods.size());
        data.add("mods", array);
        return ToolResult.ok(mods.size() + " mods instalados", Json.toJson(data));
    }
}
