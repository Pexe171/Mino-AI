package com.minecopilot.tools.builtin;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.minecopilot.game.PlayerContext;
import com.minecopilot.security.PermissionLevel;
import com.minecopilot.tools.CopilotTool;
import com.minecopilot.tools.ToolContext;
import com.minecopilot.tools.ToolResult;
import com.minecopilot.util.Json;

import java.util.Map;

/** Entidades proximas ao jogador, com distancia e hostilidade. */
public final class NearbyEntitiesTool implements CopilotTool {
    @Override
    public String name() {
        return "nearby_entities";
    }

    @Override
    public String description() {
        return "Lista entidades proximas (mobs, animais, jogadores) com distancia e se sao hostis. "
                + "Nao revela dados de outros jogadores.";
    }

    @Override
    public String parametersSchema() {
        return """
                {"type":"object","properties":{
                  "raio":{"type":"number","description":"Raio em blocos (1-64)","minimum":1,"maximum":64}
                }}
                """;
    }

    @Override
    public PermissionLevel permission() {
        return PermissionLevel.READ;
    }

    @Override
    public ToolResult execute(ToolContext context, Map<String, Object> arguments) {
        double radius = arguments.get("raio") instanceof Double d ? d : 16.0;
        JsonArray entities = PlayerContext.nearbyEntities(context.player(), radius, 40);
        JsonObject data = Json.object();
        data.add("entidades", entities);
        return ToolResult.ok(entities.size() + " entidade(s) proxima(s)", Json.toJson(data));
    }
}
