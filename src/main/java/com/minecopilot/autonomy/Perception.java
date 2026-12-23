package com.minecopilot.autonomy;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.minecopilot.core.BlockPosHelper;
import com.minecopilot.util.Json;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.tags.FluidTags;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;

import java.util.ArrayList;
import java.util.List;

/**
 * Percepcao do agente: leitura limitada do mundo ao redor do jogador.
 *
 * <p>Tudo roda na thread do servidor e em volume limitado (raio maximo
 * configuravel), para nunca travar o tick. Devolve dados estruturados que a IA
 * usa para planejar e que as tarefas usam para escolher alvos.</p>
 */
public final class Perception {
    private Perception() {}

    public record Snapshot(List<BlockPos> hazards, List<Entity> hostiles, List<Entity> passives,
                           List<ItemEntity> drops, List<BlockPos> interestingBlocks) {
        public boolean hasLavaNearby() {
            return !hazards.isEmpty();
        }
    }

    /**
     * Escaneia o entorno.
     *
     * @param radius raio horizontal em blocos (limitado a 24)
     * @param blockFilter id de bloco procurado (opcional, vazio = nenhum)
     */
    public static Snapshot scan(LivingEntity player, int radius, String blockFilter) {
        int r = Math.max(2, Math.min(radius, 24));
        BlockPos center = player.blockPosition();
        List<BlockPos> hazards = new ArrayList<>();
        List<BlockPos> interesting = new ArrayList<>();
        ResourceLocation filter = blockFilter == null || blockFilter.isBlank()
                ? null : ResourceLocation.tryParse(blockFilter);

        boolean trees = "#minecraft:logs".equals(blockFilter);
        var exact = filter == null ? null : BuiltInRegistries.BLOCK.getOptional(filter).orElse(null);
        BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();
        for (int dy = -6; dy <= 6; dy++) {
            for (int dx = -r; dx <= r; dx++) {
                for (int dz = -r; dz <= r; dz++) {
                    cursor.set(center.getX() + dx, center.getY() + dy, center.getZ() + dz);
                    if (!player.level().hasChunkAt(cursor)) continue;
                    BlockState state = player.level().getBlockState(cursor);
                    if (state.isEmpty()) continue;
                    if (state.getFluidState().is(FluidTags.LAVA)) {
                        if (hazards.size() < 64) hazards.add(cursor.immutable());
                        continue;
                    }
                    if (trees ? state.is(BlockTags.LOGS) && treeBase(player, cursor)
                            : exact != null && state.is(exact)) {
                        interesting.add(cursor.immutable());
                    }
                }
            }
        }

        interesting.sort(java.util.Comparator.comparingDouble(center::distSqr));
        if (interesting.size() > 64) interesting.subList(64,interesting.size()).clear();
        AABB box = player.getBoundingBox().inflate(r);
        List<Entity> hostiles = new ArrayList<>();
        List<Entity> passives = new ArrayList<>();
        List<ItemEntity> drops = new ArrayList<>();
        for (Entity entity : player.level().getEntities(player, box, e -> e.isAlive() && e != player)) {
            if (entity instanceof ItemEntity item) {
                if (drops.size() < 64) drops.add(item);
            } else if (entity.getType().getCategory() == MobCategory.MONSTER) {
                if (hostiles.size() < 32) hostiles.add(entity);
            } else if (passives.size() < 32) {
                passives.add(entity);
            }
        }
        return new Snapshot(hazards, hostiles, passives, drops, interesting);
    }

    // A hint for the model, never authorization to break the block.
    private static boolean treeBase(LivingEntity observer, BlockPos pos) {
        var level = observer.level();
        if (!level.getBlockState(pos.below()).is(BlockTags.DIRT)
                || !level.getBlockState(pos.above()).is(BlockTags.LOGS)) return false;
        for (int y = 2; y <= 14; y++) {
            var top = pos.above(y);
            for (var face : net.minecraft.core.Direction.Plane.HORIZONTAL) {
                var side = top.relative(face);
                if (level.hasChunkAt(side) && naturalLeaves(level.getBlockState(side))) return true;
            }
            var state = level.getBlockState(top);
            if (!state.is(BlockTags.LOGS)) return naturalLeaves(state);
        }
        return false;
    }

    private static boolean naturalLeaves(BlockState state) {
        return state.is(BlockTags.LEAVES) && !state.getOptionalValue(LeavesBlock.PERSISTENT).orElse(false);
    }

    /** Serializa o snapshot para o modelo (compacto, com distancias). */
    public static JsonObject toJson(LivingEntity player, Snapshot snapshot) {
        JsonObject out = Json.object();
        out.addProperty("lava_proxima", snapshot.hazards().size());
        out.addProperty("hostis_proximos", snapshot.hostiles().size());
        out.addProperty("itens_no_chao", snapshot.drops().size());

        JsonArray hostiles = new JsonArray();
        for (Entity e : snapshot.hostiles()) {
            JsonObject o = Json.object();
            o.addProperty("tipo", BuiltInRegistries.ENTITY_TYPE.getKey(e.getType()).toString());
            o.addProperty("distancia", BlockPosHelper.round(e.distanceTo(player)));
            o.addProperty("vida", BlockPosHelper.round(e instanceof net.minecraft.world.entity.LivingEntity living
                    ? living.getHealth() : 0));
            hostiles.add(o);
        }
        out.add("hostis", hostiles);

        JsonArray drops = new JsonArray();
        for (ItemEntity item : snapshot.drops()) {
            JsonObject o = Json.object();
            o.addProperty("item", BuiltInRegistries.ITEM.getKey(item.getItem().getItem()).toString());
            o.addProperty("quantidade", item.getItem().getCount());
            o.addProperty("distancia", BlockPosHelper.round(item.distanceTo(player)));
            drops.add(o);
        }
        out.add("itens", drops);
        return out;
    }
}
