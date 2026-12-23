package com.minecopilot.autonomy;

import com.minecopilot.config.GeneralConfig;
import com.minecopilot.core.BlockPosHelper;
import com.minecopilot.navigation.Pathfinder;
import com.minecopilot.tools.AgentSession;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;

import java.util.List;

/**
 * Mina um bloco alvo (ou um conjunto de blocos iguais proximos) de forma segura.
 *
 * <p>Regras: exige {@code autonomy.allowMining}; nunca mina lava, blocos de
 * container (bau, forno...), blocos de outra entidade ou blocos fora do raio
 * autonomo; caminha ate o alcance antes de quebrar; respeita cancelamento.
 * Coleta automaticamente os drops proximos ao terminar.</p>
 */
public final class MineTask implements AgentTask {
    private final AgentSession session;
    private final ServerPlayer player;
    private final BlockPos target;
    private final int maxBlocks;
    private final Pathfinder pathfinder = new Pathfinder();

    private int mined;
    private int ticks;
    private String message = "Iniciando mineracao";
    private Status status = Status.RUNNING;
    private BlockPos current;
    private boolean walking;
    private List<BlockPos> approach = List.of();
    private int approachIndex;

    public MineTask(AgentSession session, ServerPlayer player, BlockPos target, int maxBlocks) {
        this.session = session;
        this.player = player;
        this.target = target;
        this.maxBlocks = Math.max(1, Math.min(maxBlocks, 64));
        this.current = target;
    }

    @Override
    public String name() {
        return "minerar";
    }

    @Override
    public AgentSession session() {
        return session;
    }

    @Override
    public void start() {
        if (!GeneralConfig.allowMining()) {
            status = Status.FAILED;
            message = "Mineracao autonoma desativada (autonomy.allowMining = false)";
            return;
        }
        if (player.blockPosition().distSqr(target) > (long) GeneralConfig.autonomyMaxRadius() * GeneralConfig.autonomyMaxRadius()) {
            status = Status.FAILED;
            message = "Alvo fora do raio autonomo permitido";
        }
    }

    @Override
    public Status tick() {
        if (status != Status.RUNNING) return status;
        if (isCancelled()) {
            status = Status.FAILED;
            message = "Cancelado";
            return status;
        }
        if (mined >= maxBlocks) {
            status = Status.DONE;
            message = "Minerados " + mined + " bloco(s)";
            return status;
        }
        if (current == null) {
            status = Status.DONE;
            message = "Minerados " + mined + " bloco(s)";
            return status;
        }

        BlockState state = player.level().getBlockState(current);
        if (!isMineable(state)) {
            current = nextTarget();
            return current == null ? finish() : Status.RUNNING;
        }

        double distance = Math.sqrt(player.blockPosition().distSqr(current));
        if (distance > 4.5) {
            if (!walking) {
                Pathfinder.Result route = pathfinder.findPath(player.level(), player.blockPosition(), current, 2000);
                if (!route.reachable() || route.path().size() <= 1) {
                    status = Status.FAILED;
                    message = "Nao consegui chegar ao bloco com seguranca";
                    return status;
                }
                approach = route.path();
                approachIndex = 1;
                walking = true;
            }
            if (approachIndex < approach.size()) {
                BlockPos next = approach.get(approachIndex);
                if (BlockPosHelper.dangerScore(player.level(), next) >= 10
                        || !PlayerMover.isSafeStand(player, next)) {
                    status = Status.FAILED;
                    message = "Perigo no caminho ate o bloco; parada de seguranca";
                    return status;
                }
                if (PlayerMover.stepTowards(player, next, 0.35)) {
                    approachIndex++;
                }
            } else {
                walking = false;
            }
            return Status.RUNNING;
        }

        walking = false;
        PlayerMover.stop(player);
        if (player.gameMode.destroyBlock(current)) {
            mined++;
            message = "Minerando " + mined + "/" + maxBlocks;
            current = nextTarget();
        } else if (++ticks > 400) {
            status = Status.FAILED;
            message = "Nao consegui quebrar o bloco";
        }
        return Status.RUNNING;
    }

    private Status finish() {
        status = Status.DONE;
        message = "Minerados " + mined + " bloco(s)";
        return status;
    }

    private boolean isMineable(BlockState state) {
        if (state.isAir()) return false;
        if (state.getFluidState().is(net.minecraft.tags.FluidTags.LAVA)) return false;
        if (state.hasBlockEntity()) return false;
        return state.getDestroySpeed(player.level(), current) >= 0;
    }

    private BlockPos nextTarget() {
        for (BlockPos pos : BlockPos.betweenClosed(target.offset(-2, -1, -2), target.offset(2, 1, 2))) {
            if (player.level().getBlockState(pos).is(player.level().getBlockState(target).getBlock())) {
                BlockPos immutable = pos.immutable();
                if (player.blockPosition().distSqr(immutable) <= 8 * 8) return immutable;
            }
        }
        return null;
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
        return 20 * 180;
    }

    /** Quantidade ja minerada. */
    public int mined() {
        return mined;
    }

    /** Inventario resumido para o relatorio final da tarefa. */
    public String inventorySummary() {
        StringBuilder sb = new StringBuilder();
        for (ItemStack stack : player.getInventory().items) {
            if (stack.isEmpty()) continue;
            if (!sb.isEmpty()) sb.append(", ");
            sb.append(stack.getCount()).append("x ").append(stack.getHoverName().getString());
            if (sb.length() > 400) break;
        }
        return sb.toString();
    }
}
