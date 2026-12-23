package com.minecopilot.tools.builtin;

import com.minecopilot.companion.CompanionData;
import com.minecopilot.companion.MineIOCompanion;
import com.minecopilot.config.GeneralConfig;
import com.minecopilot.security.PermissionLevel;
import com.minecopilot.tools.*;
import com.minecopilot.util.Json;
import net.minecraft.core.registries.BuiltInRegistries;
import java.util.Map;

public final class CompanionStatusTool implements CopilotTool {
    public String name() { return "companion_status"; }
    public String description() { return "Estado, recursos e tarefa mais recente do robô do solicitante."; }
    public String parametersSchema() { return "{\"type\":\"object\",\"properties\":{}}"; }
    public PermissionLevel permission() { return PermissionLevel.READ; }

    public ToolResult execute(ToolContext context, Map<String,Object> args) {
        var player = context.player();
        var entry = CompanionData.get(player.server).entry(player.getUUID());
        var bot = MineIOCompanion.find(player);
        var data = Json.object();
        data.addProperty("presente", bot != null);
        if (bot != null && GeneralConfig.sharePosition()) {
            data.addProperty("posicao", bot.blockPosition().toShortString());
        }
        if (entry.task != null) data.add("tarefa", Json.parseObject(entry.task.result().dataJson()));
        var resources = Json.object();
        for (var stack : entry.inventory.getItems()) {
            if (stack.isEmpty()) continue;
            String id = BuiltInRegistries.ITEM.getKey(stack.getItem()).toString();
            resources.addProperty(id, entry.inventory.countItem(stack.getItem()));
        }
        if (GeneralConfig.shareInventory()) data.add("recursos", resources);
        return ToolResult.ok("Estado do MINO", Json.toJson(data));
    }
}
