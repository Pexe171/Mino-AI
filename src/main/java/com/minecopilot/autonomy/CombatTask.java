package com.minecopilot.autonomy;

import com.minecopilot.tools.AgentSession;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobCategory;

/**
 * Combate defensivo controlado.
 *
 * <p>Ataca apenas monstros hostis dentro do raio, um golpe por vez, com pausa
 * entre golpes (cooldown real do jogador) e recuo quando a vida esta critica.
 * Nunca ataca outras entidades. Cancela imediatamente ao receber a ordem.</p>
 */
public final class CombatTask implements AgentTask {
    private static final double ATTACK_RANGE = 3.2;

    private final AgentSession session;
    private final ServerPlayer player;
    private final double radius;
    private final int maxKills;

    private int kills;
    private int ticks;
    private int cooldown;
    private String message = "Procurando monstros";
    private Status status = Status.RUNNING;
    private LivingEntity target;

    public CombatTask(AgentSession session, ServerPlayer player, double radius, int maxKills) {
        this.session = session;
        this.player = player;
        this.radius = Math.max(3, Math.min(radius, 32));
        this.maxKills = Math.max(1, maxKills);
    }

    @Override
    public String name() {
        return "combater";
    }

    @Override
    public AgentSession session() {
        return session;
    }

    @Override
    public Status tick() {
        if (status != Status.RUNNING) return status;
        if (isCancelled()) {
            status = Status.FAILED;
            message = "Cancelado";
            return status;
        }
        if (player.getHealth() < 6.0f) {
            status = Status.FAILED;
            message = "Vida baixa: recuando para proteger o jogador";
            return status;
        }
        if (kills >= maxKills) return finish();

        if (target == null || !target.isAlive() || target.distanceToSqr(player) > radius * radius) {
            target = nearestHostile();
            if (target == null) return finish();
        }

        BlockPos targetPos = target.blockPosition();
        if (PlayerMover.isSafeStand(player, targetPos)) {
            PlayerMover.stepTowards(player, targetPos, 0.4);
        }
        if (cooldown > 0) cooldown--;
        double distance = player.distanceToSqr(target);
        if (distance <= ATTACK_RANGE * ATTACK_RANGE && cooldown == 0 && isHostile(target)) {
            player.attack(target);
            cooldown = 12;
            if (!target.isAlive()) kills++;
        }
        if (++ticks > 20 * 90) {
            status = Status.FAILED;
            message = "Tempo esgotado em combate";
        }
        return Status.RUNNING;
    }

    private Status finish() {
        status = Status.DONE;
        message = kills == 0 ? "Nenhum monstro ao redor" : kills + " monstro(s) derrotado(s)";
        return status;
    }

    /** Ultima checagem antes de cada golpe: nunca atacar algo que nao seja monstro. */
    private static boolean isHostile(LivingEntity entity) {
        return entity instanceof Mob mob && mob.isAlive()
                && mob.getType().getCategory() == MobCategory.MONSTER;
    }

    private LivingEntity nearestHostile() {
        LivingEntity best = null;
        double bestDistance = radius * radius;
        for (Entity entity : player.level().getEntities(player,
                player.getBoundingBox().inflate(radius),
                e -> e instanceof Mob mob && mob.isAlive()
                        && mob.getType().getCategory() == MobCategory.MONSTER)) {
            double d = entity.distanceToSqr(player);
            if (d < bestDistance) {
                bestDistance = d;
                best = (LivingEntity) entity;
            }
        }
        return best;
    }

    @Override
    public String resultMessage() {
        return message;
    }

    @Override
    public void cancel(String reason) {
        PlayerMover.stop(player);
        target = null;
        message = reason == null ? "Cancelado" : reason;
    }

    @Override
    public int timeoutTicks() {
        return 20 * 100;
    }

    /** Abates confirmados nesta tarefa. */
    public int kills() {
        return kills;
    }
}
