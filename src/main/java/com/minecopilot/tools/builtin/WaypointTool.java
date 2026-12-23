package com.minecopilot.tools.builtin;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.minecopilot.navigation.WaypointManager;
import com.minecopilot.security.PermissionLevel;
import com.minecopilot.tools.CopilotTool;
import com.minecopilot.tools.ToolContext;
import com.minecopilot.tools.ToolResult;
import com.minecopilot.util.Json;

import java.util.Map;

/** Cria, lista e remove marcadores de coordenadas. */
public final class WaypointTool implements CopilotTool {
    private final WaypointManager waypoints;

    public WaypointTool(WaypointManager waypoints) {
        this.waypoints = waypoints;
    }

    @Override
    public String name() {
        return "waypoints";
    }

    @Override
    public String description() {
        return "Gerencia marcadores de coordenadas: acao=adicionar (nome + x/y/z), listar ou remover. "
                + "Use para guardar base, minas, estruturas encontradas.";
    }

    @Override
    public String parametersSchema() {
        return """
                {"type":"object","properties":{
                  "acao":{"type":"string","enum":["adicionar","listar","remover"],"description":"Operacao"},
                  "nome":{"type":"string","description":"Nome do marcador (adicionar/remover)"},
                  "x":{"type":"integer"},"y":{"type":"integer"},"z":{"type":"integer"}
                },"required":["acao"]}
                """;
    }

    @Override
    public PermissionLevel permission() {
        return PermissionLevel.SUGGEST;
    }

    @Override
    public ToolResult execute(ToolContext context, Map<String, Object> arguments) {
        var waypoints = this.waypoints.forOwner(context.playerId());
        String action = String.valueOf(arguments.getOrDefault("acao", "listar"));
        switch (action) {
            case "adicionar" -> {
                String name = String.valueOf(arguments.getOrDefault("nome", "marcador"));
                int x = intArg(arguments, "x", context.player().blockPosition().getX());
                int y = intArg(arguments, "y", context.player().blockPosition().getY());
                int z = intArg(arguments, "z", context.player().blockPosition().getZ());
                String dimension = context.player().level().dimension().location().toString();
                var w = waypoints.add(name, x, y, z, dimension);
                return ToolResult.ok("Marcador '" + name + "' criado", Json.toJson(w.toJson()));
            }
            case "remover" -> {
                String name = String.valueOf(arguments.getOrDefault("nome", ""));
                boolean removed = waypoints.remove(name);
                return removed
                        ? ToolResult.ok("Marcador removido: " + name)
                        : ToolResult.error("Marcador nao encontrado: " + name);
            }
            default -> {
                JsonArray array = new JsonArray();
                waypoints.all().forEach(w -> array.add(w.toJson()));
                JsonObject data = Json.object();
                data.add("marcadores", array);
                return ToolResult.ok(waypoints.all().size() + " marcador(es)", Json.toJson(data));
            }
        }
    }

    private static int intArg(Map<String, Object> args, String key, int fallback) {
        Object value = args.get(key);
        return value instanceof Integer i ? i : value instanceof Double d ? d.intValue() : fallback;
    }
}
