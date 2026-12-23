package com.minecopilot.autonomy;

import com.minecopilot.tools.AgentSession;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.item.ItemEntity;

/**
 * Coleta itens caidos no chao (ou vai buscar entidades passivas proximas).
 *
 * <p>Simples e segura: anda ate o item, deixa o pickup do jogo acontecer e
 * conta o que foi coletado. Nunca ataca nada.
 */
public final class GatherTask implements AgentTask {
    private final AgentSession session;
    private final ServerPlayer player;
    private final double radius;
    private final int maxItems;

    private int collected;
    private int ticks;
    private String message = "Coletando itens";
    private Status status = Status.RUNNING;
    private ItemEntity current;

    public GatherTask(AgentSession session, ServerPlayer player, double radius, int maxItems) {
        this.session = session;
        this.player = player;
        this.radius = Math.max(2, Math.min(radius, 32));
        this.maxItems = Math.max(1, maxItems);
    }

    @Override
    public String name() {
        return "coletar";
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
        if (collected >= maxItems) return finish();

        if (current == null || !current.isAlive()) {
            current = nearestDrop();
            if (current == null) return finish();
        }

        BlockPos dropPos = current.blockPosition();
        if (PlayerMover.isSafeStand(player, dropPos)) {
            PlayerMover.stepTowards(player, dropPos, 0.35);
        }
        if (player.distanceToSqr(current) < 2.5) {
            // O pickup do jogo acontece no tick seguinte; conta e procura outro.
            collected += current.getItem().getCount();
            current = null;
        }
        if (++ticks > 20 * 90) {
            status = Status.FAILED;
            message = "Tempo esgotado coletando itens";
        }
        return Status.RUNNING;
    }

    private Status finish() {
        status = Status.DONE;
        message = "Coletados " + collected + " item(ns)";
        return status;
    }

    private ItemEntity nearestDrop() {
        ItemEntity best = null;
        double bestDistance = radius * radius;
        for (Entity entity : player.level().getEntities(player,
                player.getBoundingBox().inflate(radius), e -> e instanceof ItemEntity)) {
            double d = entity.distanceToSqr(player);
            if (d < bestDistance) {
                bestDistance = d;
                best = (ItemEntity) entity;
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
        message = reason == null ? "Cancelado" : reason;
    }

    @Override
    public int timeoutTicks() {
        return 20 * 100;
    }

    /** Total de itens coletados ate agora. */
    public int collected() {
        return collected;
    }

    /** Usado em relatorios: entidades passiveis de coleta ao redor. */
    public int nearbyDrops() {
        return player.level().getEntities(player, player.getBoundingBox().inflate(radius),
                e -> e instanceof ItemEntity).size();
    }

    /** Um alvo vivo (nao item) e uma mob? Util para decidir se deve fugir. */
    public boolean hostileNearby() {
        return player.level().getEntities(player, player.getBoundingBox().inflate(6),
                        e -> e instanceof Mob mob && mob.getType().getCategory()
                                == net.minecraft.world.entity.MobCategory.MONSTER && mob.isAlive())
                .size() > 0;
    }
}
