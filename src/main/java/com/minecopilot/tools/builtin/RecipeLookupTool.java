package com.minecopilot.tools.builtin;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.minecopilot.game.GameLookup;
import com.minecopilot.security.PermissionLevel;
import com.minecopilot.tools.CopilotTool;
import com.minecopilot.tools.ToolContext;
import com.minecopilot.tools.ToolResult;
import com.minecopilot.util.Json;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.crafting.RecipeHolder;

import java.util.List;
import java.util.Map;
import java.util.Optional;

/** Consulta receitas reais do modpack para um item. */
public final class RecipeLookupTool implements CopilotTool {
    @Override
    public String name() {
        return "lookup_recipes";
    }

    @Override
    public String description() {
        return "Busca receitas de fabricacao reais do modpack instalado para um item (por nome ou id). "
                + "Use antes de responder 'como faco X'. Se nao houver receita, diga que nao encontrou.";
    }

    @Override
    public String parametersSchema() {
        return """
                {"type":"object","properties":{
                  "item":{"type":"string","description":"Nome ou id do item"},
                  "modo":{"type":"string","enum":["resultado","ingrediente"],"description":"Buscar receitas que produzem ou que usam o item"}
                },"required":["item"]}
                """;
    }

    @Override
    public PermissionLevel permission() {
        return PermissionLevel.READ;
    }

    @Override
    public ToolResult execute(ToolContext context, Map<String, Object> arguments) {
        MinecraftServer server = context.player().getServer();
        if (server == null) return ToolResult.error("Servidor indisponivel");
        String query = String.valueOf(arguments.getOrDefault("item", ""));
        String mode = String.valueOf(arguments.getOrDefault("modo", "resultado"));

        Optional<Item> item = GameLookup.findItem(query);
        if (item.isEmpty()) {
            return ToolResult.ok("Item nao encontrado no modpack: " + query, "{\"receitas\":[]}");
        }
        List<RecipeHolder<?>> recipes = "ingrediente".equals(mode)
                ? GameLookup.recipesUsing(server, item.get())
                : GameLookup.recipesFor(server, item.get());

        JsonArray array = new JsonArray();
        int skipped = 0;
        for (var recipe : recipes) {
            if (array.size() >= 20) break;
            try {
                array.add(GameLookup.recipeToJson(server, recipe));
            } catch (RuntimeException error) {
                skipped++;
            }
        }
        if (!recipes.isEmpty() && array.isEmpty()) return ToolResult.error("Receitas encontradas mas sem detalhes legíveis");
        JsonObject data = Json.object();
        data.addProperty("item", GameLookup.itemId(item.get()));
        data.addProperty("nome", GameLookup.itemName(item.get()));
        data.addProperty("total", recipes.size());
        data.addProperty("detalhes_indisponiveis", skipped);
        data.add("receitas", array);
        String message = recipes.isEmpty()
                ? "Nenhuma receita " + (("ingrediente".equals(mode)) ? "usa" : "produz")
                    + " " + GameLookup.itemName(item.get()) + " neste modpack"
                : recipes.size() + " receita(s) encontrada(s)";
        return ToolResult.ok(message, Json.toJson(data));
    }
}
