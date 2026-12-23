package com.minecopilot.autonomy;

import com.minecopilot.config.GeneralConfig;
import com.minecopilot.core.BlockPosHelper;
import com.minecopilot.navigation.Pathfinder;
import com.minecopilot.tools.AgentSession;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;

import java.util.List;

/**
 * Move o jogador ao longo de uma rota segura, um passo por tick.
 *
 * <p>Replaneja quando a rota acaba antes do destino, para se houver perigo no
 * proximo bloco, respeita o raio maximo de autonomia e o cancelamento do agente
 * (tecla de emergencia).</p>
 */
public final class WalkTask implements AgentTask {
    private final AgentSession session;
    private final ServerPlayer player;
    private final BlockPos target;

    private final Pathfinder pathfinder = new Pathfinder();
    private List<BlockPos> path = List.of();
    private int index;
    private int replans;
    private String message = "Calculando rota";
    private Status status = Status.RUNNING;

    public WalkTask(AgentSession session, ServerPlayer player, BlockPos target) {
        this.session = session;
        this.player = player;
        this.target = target;
    }

    @Override
    public String name() {
        return "caminhar";
    }

    @Override
    public AgentSession session() {
        return session;
    }

    @Override
    public void start() {
        long max = (long) GeneralConfig.autonomyMaxRadius() * GeneralConfig.autonomyMaxRadius();
        if (player.blockPosition().distSqr(target) > max) {
            status = Status.FAILED;
            message = "Destino fora do raio autonomo permitido";
            return;
        }
        replan();
    }

    private void replan() {
        Pathfinder.Result result = pathfinder.findPath(player.level(), player.blockPosition(), target, 4000);
        path = result.path();
        index = 1;
        message = result.reachable()
                ? "Rota com " + path.size() + " passos"
                : "Destino nao alcancavel; seguindo ate onde for seguro";
        if (path.size() <= 1) {
            if (target.distSqr(player.blockPosition()) <= 4) {
                status = Status.DONE;
                message = "Destino alcancado";
            } else {
                status = Status.FAILED;
                message = "Sem rota segura ate o destino";
            }
        }
    }

    @Override
    public Status tick() {
        if (status != Status.RUNNING) return status;
        if (isCancelled()) {
            PlayerMover.stop(player);
            status = Status.FAILED;
            message = "Cancelado";
            return status;
        }
        if (player.blockPosition().distSqr(target) <= 4) {
            PlayerMover.stop(player);
            status = Status.DONE;
            message = "Destino alcancado";
            return status;
        }
        if (index >= path.size()) {
            if (++replans > 4) {
                status = Status.FAILED;
                message = "Rota instavel; desistindo para evitar risco";
                return status;
            }
            replan();
            return status;
        }

        BlockPos next = path.get(index);
        if (BlockPosHelper.dangerScore(player.level(), next) >= 10
                || !PlayerMover.isSafeStand(player, next)) {
            status = Status.FAILED;
            message = "Perigo detectado no caminho (lava, vazio ou obstaculo); parada de seguranca";
            return status;
        }

        if (PlayerMover.stepTowards(player, next, 0.35)) {
            index++;
            replans = 0;
        }
        return Status.RUNNING;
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
        return 20 * 120;
    }

    /** Distancia restante estimada ate o destino. */
    public double remaining() {
        return Math.sqrt(player.blockPosition().distSqr(target));
    }

    /** Alvo da caminhada. */
    public BlockPos target() {
        return target;
    }
}
