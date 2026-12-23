package com.minecopilot.core;

import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.Vec3;

/** Pequenos calculos de posicao compartilhados por agente e ferramentas. */
public final class BlockPosHelper {
    private BlockPosHelper() {}

    public static double round(double value) {
        return Math.round(value * 100.0) / 100.0;
    }

    public static double horizontalDistance(BlockPos a, BlockPos b) {
        return Math.hypot(a.getX() - b.getX(), a.getZ() - b.getZ());
    }

    public static BlockPos floor(Vec3 vec) {
        return BlockPos.containing(vec.x, vec.y, vec.z);
    }

    /** Custo de perigo de um bloco: maior quanto mais perto de lava/vazio. */
    public static int dangerScore(net.minecraft.world.level.BlockGetter level, BlockPos pos) {
        int score = 0;
        var state = level.getBlockState(pos);
        if (state.getFluidState().is(net.minecraft.tags.FluidTags.LAVA)) return 1000;
        for (BlockPos near : BlockPos.betweenClosed(pos.offset(-1, -1, -1), pos.offset(1, 1, 1))) {
            if (level.getBlockState(near).getFluidState().is(net.minecraft.tags.FluidTags.LAVA)) score += 10;
        }
        if (level.getBlockState(pos.below()).isAir()) score += 5;
        return score;
    }
}
