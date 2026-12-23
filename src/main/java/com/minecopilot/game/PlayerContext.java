package com.minecopilot.game;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.minecopilot.config.GeneralConfig;
import com.minecopilot.util.Json;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;

import java.util.List;

/**
 * Coleta o contexto do jogador para a IA, respeitando a configuracao de
 * privacidade. Sempre chamado na thread do servidor.
 */
public final class PlayerContext {
    private PlayerContext() {}

    public static JsonObject snapshot(ServerPlayer player) {
        JsonObject out = Json.object();
        out.addProperty("nome", player.getGameProfile().getName());

        JsonObject estado = Json.object();
        if (GeneralConfig.shareHealth()) {
            estado.addProperty("vida", round(player.getHealth()));
            estado.addProperty("vida_maxima", round(player.getMaxHealth()));
            estado.addProperty("absorcao", round(player.getAbsorptionAmount()));
        }
        if (GeneralConfig.shareHunger()) {
            estado.addProperty("fome", player.getFoodData().getFoodLevel());
            estado.addProperty("saturacao", round(player.getFoodData().getSaturationLevel()));
        }
        if (GeneralConfig.shareExperience()) {
            estado.addProperty("nivel", player.experienceLevel);
            estado.addProperty("xp_total", player.totalExperience);
        }
        if (!estado.isEmpty()) out.add("estado", estado);

        if (GeneralConfig.sharePosition()) {
            JsonObject pos = Json.object();
            pos.addProperty("x", round(player.getX()));
            pos.addProperty("y", round(player.getY()));
            pos.addProperty("z", round(player.getZ()));
            pos.addProperty("dimensao", player.level().dimension().location().toString());
            out.add("posicao", pos);
        }

        if (GeneralConfig.shareBiome()) {
            ResourceLocation biome = player.level().getBiome(player.blockPosition())
                    .unwrapKey().map(key -> key.location()).orElse(null);
            if (biome != null) out.addProperty("bioma", biome.toString());
        }

        out.addProperty("inventario_visivel", GeneralConfig.shareInventory());
        if (GeneralConfig.shareInventory()) {
            out.add("inventario", inventory(player));
        } else {
            out.addProperty("inventario_oculto", "config/minecopilot-general.toml [privacy] shareInventory=false");
        }

        if (GeneralConfig.shareLookedAt()) {
            lookedAt(player).ifPresent(block -> out.add("bloco_observado", block));
        }

        return out;
    }

    private static JsonArray inventory(ServerPlayer player) {
        JsonArray items = new JsonArray();
        var container = player.getInventory();
        for (int slot = 0; slot < container.getContainerSize(); slot++) {
            ItemStack stack = container.getItem(slot);
            if (stack.isEmpty()) continue;
            JsonObject item = Json.object();
            item.addProperty("slot", slot);
            item.addProperty("item", BuiltInRegistries.ITEM.getKey(stack.getItem()).toString());
            item.addProperty("quantidade", stack.getCount());
            String name = stack.getHoverName().getString();
            if (!name.isEmpty()) item.addProperty("nome", name);
            items.add(item);
        }
        return items;
    }

    private static java.util.Optional<JsonObject> lookedAt(ServerPlayer player) {
        if (!(player.pick(6.0, 0.0f, false) instanceof BlockHitResult hit)
                || hit.getType() != HitResult.Type.BLOCK) {
            return java.util.Optional.empty();
        }
        BlockPos pos = hit.getBlockPos();
        var state = player.level().getBlockState(pos);
        JsonObject block = Json.object();
        block.addProperty("bloco", BuiltInRegistries.BLOCK.getKey(state.getBlock()).toString());
        block.addProperty("x", pos.getX());
        block.addProperty("y", pos.getY());
        block.addProperty("z", pos.getZ());
        return java.util.Optional.of(block);
    }

    /** Coordenadas proximas de entidades, opcional e limitado. */
    public static JsonArray nearbyEntities(ServerPlayer player, double radius, int limit) {
        JsonArray out = new JsonArray();
        List<net.minecraft.world.entity.Entity> entities = player.level().getEntities(player,
                player.getBoundingBox().inflate(radius));
        int count = 0;
        for (var entity : entities) {
            if (count++ >= limit) break;
            JsonObject e = Json.object();
            e.addProperty("tipo", BuiltInRegistries.ENTITY_TYPE.getKey(entity.getType()).toString());
            e.addProperty("nome", entity.getName().getString());
            e.addProperty("distancia", round(entity.distanceTo(player)));
            e.addProperty("hostil", entity instanceof net.minecraft.world.entity.Mob mob
                    && mob.getType().getCategory() == net.minecraft.world.entity.MobCategory.MONSTER);
            out.add(e);
        }
        return out;
    }

    private static double round(double value) {
        return Math.round(value * 100.0) / 100.0;
    }
}
