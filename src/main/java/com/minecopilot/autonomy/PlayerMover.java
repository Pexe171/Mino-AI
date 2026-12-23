package com.minecopilot.autonomy;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/**
 * Movimenta o jogador em passos pequenos e validados.
 *
 * <p>Jogadores nao tem pathfinding de mob no servidor, entao o agente anda
 * avancando o jogador em direcao ao proximo no da rota, no maximo alguns
 * decimos de bloco por tick. Cada destino e checado antes: espaco livre para os
 * pes e a cabeca, chao solido abaixo e nenhuma lava. O dano de queda e zerado a
 * cada passo, e a velocidade vertical nunca e aplicada.</p>
 *
 * <p>Isso e deliberadamente conservador: o agente prefere parar a arriscar o
 * jogador cair em lava ou de um penhasco.</p>
 */
public final class PlayerMover {
    private PlayerMover() {}

    /** Distancia horizontal ate um bloco (centro). */
    public static double distanceTo(ServerPlayer player, BlockPos pos) {
        Vec3 center = Vec3.atCenterOf(pos);
        return Math.hypot(player.getX() - center.x, player.getZ() - center.z);
    }

    /**
     * Tenta andar em direcao a {@code target}.
     *
     * @return true se o jogador chegou ao destino
     */
    public static boolean stepTowards(ServerPlayer player, BlockPos target, double speed) {
        if (!isSafeStand(player, target)) return false;
        Vec3 center = Vec3.atCenterOf(target);
        Vec3 from = player.position();
        Vec3 delta = new Vec3(center.x - from.x, 0, center.z - from.z);
        double distance = delta.length();
        if (distance < 0.75) {
            if (Math.abs(center.y - from.y) > 0.6) {
                snap(player, center);
            }
            return true;
        }
        Vec3 next = from.add(delta.normalize().scale(Math.min(speed, distance)));
        snap(player, new Vec3(next.x, target.getY(), next.z));
        return false;
    }

    /** Move suavemente sem acumular queda nem impulso. */
    private static void snap(ServerPlayer player, Vec3 destination) {
        player.teleportTo(player.serverLevel(), destination.x, destination.y, destination.z,
                player.getYRot(), player.getXRot());
        player.setDeltaMovement(Vec3.ZERO);
        player.fallDistance = 0;
    }

    /** Checa se o jogador pode ocupar o bloco com seguranca. */
    public static boolean isSafeStand(ServerPlayer player, BlockPos pos) {
        BlockState feet = player.level().getBlockState(pos);
        BlockState head = player.level().getBlockState(pos.above());
        BlockState ground = player.level().getBlockState(pos.below());
        if (feet.getFluidState().is(net.minecraft.tags.FluidTags.LAVA)) return false;
        if (head.getFluidState().is(net.minecraft.tags.FluidTags.LAVA)) return false;
        if (!feet.getCollisionShape(player.level(), pos).isEmpty()) return false;
        if (!head.getCollisionShape(player.level(), pos.above()).isEmpty()) return false;
        return !ground.isAir();
    }

    /** Para qualquer movimento pendente do jogador. */
    public static void stop(ServerPlayer player) {
        player.setDeltaMovement(Vec3.ZERO);
        player.fallDistance = 0;
    }
}
