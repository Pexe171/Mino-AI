package com.minecopilot.tools.builtin;

import com.google.gson.JsonObject;
import com.minecopilot.navigation.WaypointManager;
import com.minecopilot.security.PermissionLevel;
import com.minecopilot.tools.CopilotTool;
import com.minecopilot.tools.ToolContext;
import com.minecopilot.tools.ToolResult;
import com.minecopilot.util.Json;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;

import java.util.Map;

/**
 * Encontra caminho seguro ate um destino e guia o jogador.
 *
 * <p>Implementa percepcao + avaliacao de perigo (lava, vazio, agua profunda) e
 * devolve a rota. A execucao autonoma do caminho e feita pelo agente, com
 * interrupcao imediata disponivel.</p>
 */
public final class NavigateTool implements CopilotTool {
    private final WaypointManager waypoints;
    private final com.minecopilot.navigation.Pathfinder pathfinder;

    public NavigateTool(WaypointManager waypoints, com.minecopilot.navigation.Pathfinder pathfinder) {
        this.waypoints = waypoints;
        this.pathfinder = pathfinder;
    }

    @Override
    public String name() {
        return "navigate_to";
    }

    @Override
    public String description() {
        return "Calcula uma rota segura ate coordenadas ou ate um marcador salvo, evitando lava, "
                + "quedas e obstaculos. Retorna os pontos da rota e perigos detectados.";
    }

    @Override
    public String parametersSchema() {
        return """
                {"type":"object","properties":{
                  "x":{"type":"integer","description":"Coordenada X destino"},
                  "y":{"type":"integer","description":"Coordenada Y destino (opcional)"},
                  "z":{"type":"integer","description":"Coordenada Z destino"},
                  "marcador":{"type":"string","description":"Alternativa: nome de um marcador salvo"},
                  "raio_maximo":{"type":"integer","description":"Raio maximo em blocos","minimum":1,"maximum":1024}
                }}
                """;
    }

    @Override
    public PermissionLevel permission() {
        return PermissionLevel.SUGGEST;
    }

    @Override
    public String describeAction(Map<String, Object> arguments) {
        return "Calcular rota para " + arguments;
    }

    @Override
    public ToolResult execute(ToolContext context, Map<String, Object> arguments) {
        var waypoints = this.waypoints.forOwner(context.playerId());
        ServerPlayer player = context.player();
        var origin = player.blockPosition();
        String dimension = player.level().dimension().location().toString();

        int tx;
        int ty;
        int tz;
        String marker = arguments.get("marcador") instanceof String s ? s : "";
        if (!marker.isBlank()) {
            var wp = waypoints.all().stream()
                    .filter(w -> w.name().equalsIgnoreCase(marker)).findFirst().orElse(null);
            if (wp == null) return ToolResult.error("Marcador nao encontrado: " + marker);
            if (!wp.dimension().equals(dimension)) return ToolResult.error("Marcador em outra dimensão");
            tx = wp.x();
            ty = wp.y();
            tz = wp.z();
            dimension = wp.dimension();
        } else {
            tx = intArg(arguments, "x", origin.getX());
            ty = intArg(arguments, "y", origin.getY());
            tz = intArg(arguments, "z", origin.getZ());
        }

        int maxRadius = intArg(arguments, "raio_maximo", 256);
        double distance = Math.sqrt(origin.distSqr(new BlockPos(tx, ty, tz)));
        if (distance > maxRadius) {
            return ToolResult.error("Destino a " + Math.round(distance) + " blocos, acima do raio maximo de "
                    + maxRadius);
        }

        var result = pathfinder.findPath(player.level(), origin, new BlockPos(tx, ty, tz), 4000);
        JsonObject data = Json.object();
        data.addProperty("destino", tx + " " + ty + " " + tz);
        data.addProperty("distancia", Math.round(distance));
        data.addProperty("dimensao", dimension);
        data.addProperty("alcancavel", result.reachable());
        data.addProperty("passos", result.path().size());
        data.addProperty("perigos", result.hazards());
        var pathArray = new com.google.gson.JsonArray();
        result.path().forEach(p -> pathArray.add(p.getX() + "," + p.getY() + "," + p.getZ()));
        data.add("rota", pathArray);

        return result.reachable()
                ? ToolResult.ok("Rota encontrada com " + result.path().size() + " passos", Json.toJson(data))
                : new ToolResult(ToolResult.Status.ERROR, "Destino nao alcancavel com seguranca; rota parcial de "
                    + result.path().size() + " passos. Perigos: " + result.hazards(), Json.toJson(data));
    }

    private static int intArg(Map<String, Object> args, String key, int fallback) {
        Object value = args.get(key);
        return value instanceof Integer i ? i : value instanceof Double d ? d.intValue() : fallback;
    }
}
