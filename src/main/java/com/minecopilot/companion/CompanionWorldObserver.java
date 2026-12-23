package com.minecopilot.companion;

import com.minecopilot.config.GeneralConfig;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.FallingBlock;
import net.minecraft.world.level.pathfinder.Path;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

record CompanionWorldObserver(ServerLevel level, MineIOCompanion bot, BlockPos origin) {
    boolean allowed(BlockPos pos) {
        return level.isInWorldBounds(pos) && level.getWorldBorder().isWithinBounds(pos)
                && origin.distSqr(pos) <= Math.pow(GeneralConfig.autonomyMaxRadius(), 2)
                && level.hasChunkAt(pos);
    }

    boolean safe(BlockPos feet) {
        if (!allowed(feet)) return false;
        var ground = level.getBlockState(feet.below());
        if (!ground.isFaceSturdy(level, feet.below(), Direction.UP)
                || !ground.getFluidState().isEmpty() || ground.is(Blocks.MAGMA_BLOCK)
                || ground.is(Blocks.CACTUS) || ground.is(Blocks.CAMPFIRE)
                || ground.is(Blocks.SOUL_CAMPFIRE)) return false;
        return level.isEmptyBlock(feet) && level.isEmptyBlock(feet.above())
                && level.noCollision(bot, bot.getDimensions(bot.getPose()).makeBoundingBox(feet.getBottomCenter()));
    }

    boolean routeSafe(Path path) {
        if (path == null || !path.canReach()) return false;
        BlockPos prev = bot.blockPosition();
        for (int i = path.getNextNodeIndex(); i < path.getNodeCount(); i++) {
            BlockPos node = path.getNodePos(i);
            if (!safe(node) || prev.getY() - node.getY() > GeneralConfig.maxFall()
                    || node.getY() - prev.getY() > 1) return false;
            prev = node;
        }
        return true;
    }

    boolean canBreak(BlockPos pos) {
        if (!allowed(pos) || !level.hasChunksAt(pos.offset(-1,-1,-1), pos.offset(1,1,1))) return false;
        var state = level.getBlockState(pos);
        if (state.isAir() || state.hasBlockEntity() || state.getDestroySpeed(level, pos) < 0
                || !state.getFluidState().isEmpty() || state.getBlock() instanceof FallingBlock
                || state.is(Blocks.TNT) || state.is(Blocks.FIRE) || state.is(Blocks.NETHER_PORTAL)
                || state.getCollisionShape(level, pos).isEmpty()) return false;
        var column = new AABB(pos).expandTowards(0, level.getMaxBuildHeight() - pos.getY(), 0);
        if (bot.getBoundingBox().intersects(column)
                || !level.getEntities(bot, column, e -> e instanceof Player || e instanceof MineIOCompanion).isEmpty()) return false;
        if (level.getBlockState(pos.above()).getBlock() instanceof FallingBlock) return false;
        // Avoid undermining decorations, containers and structures relying on this surface.
        for (Direction face : Direction.values()) {
            var neighbor = level.getBlockState(pos.relative(face));
            if (!neighbor.getFluidState().isEmpty() || neighbor.hasBlockEntity()
                    || (!neighbor.isAir() && !neighbor.isCollisionShapeFullBlock(level, pos.relative(face)))) return false;
        }
        return true;
    }

    boolean visible(Vec3 point, BlockPos block) {
        var hit = level.clip(new ClipContext(bot.getEyePosition(), point,
                ClipContext.Block.COLLIDER, ClipContext.Fluid.ANY, bot));
        return block == null ? hit.getType() == HitResult.Type.MISS
                : hit.getType() == HitResult.Type.BLOCK && hit.getBlockPos().equals(block);
    }
}
