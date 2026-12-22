package com.minecopilot.tools.builtin;

import com.minecopilot.game.PlayerContext;
import com.minecopilot.security.PermissionLevel;
import com.minecopilot.tools.CopilotTool;
import com.minecopilot.tools.ToolContext;
import com.minecopilot.tools.ToolResult;

import java.util.Map;

/** Consulta o estado atual do jogador (privacidade respeitada pela config). */
public final class PlayerStatusTool implements CopilotTool {
    @Override
    public String name() {
        return "player_status";
    }

    @Override
    public String description() {
        return "Retorna vida, fome, experiencia, posicao, dimensao, bioma, inventario (se permitido) "
                + "e bloco observado do jogador. Use sempre que precisar do estado real do jogo.";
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
        var snapshot = PlayerContext.snapshot(context.player());
        return ToolResult.ok("Estado do jogador consultado",
                com.minecopilot.util.Json.toJson(snapshot));
    }
}
