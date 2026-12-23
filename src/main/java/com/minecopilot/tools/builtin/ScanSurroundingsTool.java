package com.minecopilot.tools.builtin;

import com.google.gson.JsonObject;
import com.minecopilot.autonomy.Perception;
import com.minecopilot.security.PermissionLevel;
import com.minecopilot.tools.CopilotTool;
import com.minecopilot.tools.ToolContext;
import com.minecopilot.tools.ToolResult;
import com.minecopilot.util.Json;

import java.util.Map;

/** Percepcao do entorno: perigos, monstros, itens no chao e blocos de interesse. */
public final class ScanSurroundingsTool implements CopilotTool {
    @Override
    public String name() {
        return "scan_surroundings";
    }

    @Override
    public String description() {
        return "Le o entorno do MINO ou, se ausente, do jogador: lava proxima, monstros hostis com distancia e vida, "
                + "itens no chao e blocos de um tipo (opcional). Use antes de navegar, minerar ou coletar.";
    }

    @Override
    public String parametersSchema() {
        return """
                {"type":"object","properties":{
                  "raio":{"type":"integer","description":"Raio horizontal em blocos (2-24)","minimum":2,"maximum":24},
                  "bloco":{"type":"string","description":"Id de bloco a localizar, ex: minecraft:diamond_ore (opcional)"}
                }}
                """;
    }

    @Override
    public PermissionLevel permission() {
        return PermissionLevel.READ;
    }

    @Override
    public ToolResult execute(ToolContext context, Map<String, Object> arguments) {
        int radius = intArg(arguments, "raio", 10);
        String block = arguments.get("bloco") instanceof String s ? s : "";
        var bot = com.minecopilot.companion.MineIOCompanion.find(context.player());
        var observer = bot == null ? context.player() : bot;
        Perception.Snapshot snapshot = Perception.scan(observer, radius, block);
        JsonObject data = Perception.toJson(observer, snapshot);
        data.addProperty("origem", bot == null ? "jogador" : "MINO");
        if (!block.isBlank()) {
            var array = new com.google.gson.JsonArray();
            snapshot.interestingBlocks().forEach(p -> array.add(p.getX() + "," + p.getY() + "," + p.getZ()));
            data.add("blocos_encontrados", array);
        }
        String summary = "Lava: " + snapshot.hazards().size()
                + ", hostis: " + snapshot.hostiles().size()
                + ", itens: " + snapshot.drops().size();
        return ToolResult.ok(summary, Json.toJson(data));
    }

    private static int intArg(Map<String, Object> args, String key, int fallback) {
        Object value = args.get(key);
        return value instanceof Integer i ? i : value instanceof Double d ? d.intValue() : fallback;
    }
}
