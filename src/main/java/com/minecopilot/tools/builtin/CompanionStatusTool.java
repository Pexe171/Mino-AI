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
    public String description() { return "Estado do MINO, sua própria mochila, equipamentos, mineração e tarefa. Use para perguntas sobre o inventário do assistente."; }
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
        data.addProperty("mineracao_habilitada", GeneralConfig.autonomyEnabled() && GeneralConfig.allowMining());
        if (!GeneralConfig.allowMining()) data.addProperty("bloqueio_mineracao", "config/minecopilot-general.toml [autonomy] allowMining=false");
        data.addProperty("mochila_visivel", GeneralConfig.shareCompanionInventory());
        if (GeneralConfig.shareCompanionInventory()) {
            var resources = Json.object();
            var slots = new com.google.gson.JsonArray();
            var inventory = entry.inventory;
            for (int i = 0; i < inventory.getContainerSize(); i++) {
                var stack = inventory.getItem(i);
                if (stack.isEmpty()) continue;
                String id = BuiltInRegistries.ITEM.getKey(stack.getItem()).toString();
                resources.addProperty(id, inventory.countItem(stack.getItem()));
                var detail = Json.object();
                detail.addProperty("slot", i);
                detail.addProperty("item", id);
                detail.addProperty("nome", stack.getHoverName().getString());
                detail.addProperty("quantidade", stack.getCount());
                if (stack.isDamageableItem()) detail.addProperty("durabilidade", stack.getMaxDamage() - stack.getDamageValue());
                slots.add(detail);
            }
            data.add("recursos", resources);
            data.add("mochila", slots);
        } else {
            data.addProperty("mochila_oculta", "config/minecopilot-general.toml [privacy] shareCompanionInventory=false");
        }
        return ToolResult.ok("Estado do MINO", Json.toJson(data));
    }
}
