package com.minecopilot.companion;

import com.minecopilot.autonomy.AutonomyController;
import com.minecopilot.config.GeneralConfig;
import com.minecopilot.tools.ToolContext;
import com.minecopilot.tools.ToolResult;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

import java.util.*;
import java.util.concurrent.CompletableFuture;

import static com.minecopilot.companion.CompanionTask.State;

/** Server-thread authority. A task owns the bot until its result has been committed. */
public final class CompanionTaskManager {
    private record Run(CompanionTask task, MineIOCompanion bot, ServerPlayer player,
                       AutonomyController controller, CompletableFuture<ToolResult> result) {}
    private final Map<UUID,Run> running = new HashMap<>();
    private final MinecraftServer server;

    public CompanionTaskManager(MinecraftServer server) {
        this.server = server;
    }

    public CompletableFuture<ToolResult> start(ToolContext context, Map<String,Object> args) {
        var player = context.player();
        if (player.server != server || !server.isSameThread() || !player.isAlive() || player.isRemoved()
                || player.isSpectator() || !GeneralConfig.autonomyEnabled()) return error("Contexto indisponível");
        var owner = player.getUUID();
        var bot = MineIOCompanion.find(player);
        if (context.isCancelled()) return CompletableFuture.completedFuture(ToolResult.cancelled());
        if (bot == null) return error("Use /mineio chamar primeiro");
        if (running.containsKey(owner)) return error("Há uma tarefa em execução");
        var data = CompanionData.get(server);
        var entry = data.entry(owner);
        var task = entry.task;
        boolean resuming = "retomar".equals(args.get("acao"));
        if (resuming) {
            if (task == null || task.companion == null || task.dimension == null || task.state != State.PAUSED || task.uncertain || !owner.equals(task.owner)
                    || !task.id.toString().equals(args.get("id")) || !task.companion.equals(bot.getUUID())
                    || !task.dimension.equals(entry.dimension)) return error("Retomada inválida ou dimensão incorreta");
            if (task.skill.equals("minerar") && !GeneralConfig.allowMining()) {
                task.pause("Mineração desativada");
                data.setDirty();
                return CompletableFuture.completedFuture(task.result());
            }
            task.reason = "";
        } else {
            if (task != null && task.state == State.PAUSED) return error("Retome a tarefa pausada ou cancele com P");
            var skill = CompanionSkill.find((String) args.get("acao"));
            task = new CompanionTask();
            task.owner = owner;
            task.companion = bot.getUUID();
            task.dimension = entry.dimension;
            task.goal = context.objective();
            task.skill = skill.id;
            task.steps = skill.steps;
            task.origin = bot.blockPosition().asLong();
            task.state = State.PLANNING;
            task.step = "planejar";
            task.requested = 1;
            entry.task = task;
            data.setDirty();
            var failure = plan(task, skill, bot, args);
            if (failure != null) {
                task.state = State.FAILED;
                task.reason = failure;
                return CompletableFuture.completedFuture(task.result());
            }
        }
        var controller = new AutonomyController();
        var executor = new CompanionActionExecutor(context, task, bot, entry.inventory, resuming);
        task.state = State.EXECUTING;
        bot.waitHere();
        bot.working = true;
        controller.submit(executor);
        Run run = new Run(task, bot, player, controller, new CompletableFuture<>());
        running.put(owner, run);
        data.setDirty();
        return run.result;
    }

    private String plan(CompanionTask task, CompanionSkill skill, MineIOCompanion bot, Map<String,Object> args) {
        if (skill == CompanionSkill.GATHER) {
            task.requested = (int) args.getOrDefault("max_itens", 1);
            task.radius = Math.min(GeneralConfig.gatherRadius(), (int) args.getOrDefault("raio", GeneralConfig.gatherRadius()));
            task.resource = (String) args.getOrDefault("item", "");
            return null;
        }
        if (!args.containsKey("x") || !args.containsKey("z")) return "Faltam coordenadas x,z";
        var pos = new BlockPos((int) args.get("x"), (int) args.getOrDefault("y", bot.getBlockY()), (int) args.get("z"));
        var world = new CompanionWorldObserver((net.minecraft.server.level.ServerLevel) bot.level(), bot, bot.blockPosition());
        if (!world.allowed(pos)) return "Destino fora do raio ou não carregado";
        if (skill == CompanionSkill.WALK) {
            task.targets.add(pos.asLong());
            return null;
        }
        if (!GeneralConfig.allowMining()) return "Mineração desativada em config/minecopilot-general.toml [autonomy] allowMining=false";
        if (!args.containsKey("y")) return "Falta a coordenada y do bloco";
        task.requested = (int) args.getOrDefault("max_blocos", 1);
        task.resource = (String) args.getOrDefault("bloco", "");
        var state = bot.level().getBlockState(pos);
        if (!BuiltInRegistries.BLOCK.getKey(state.getBlock()).toString().equals(task.resource)) return "Alvo divergente";
        // Freeze a connected, bounded vein before the first block turns into air.
        var queue = new ArrayDeque<BlockPos>();
        var seen = new HashSet<BlockPos>();
        queue.add(pos);
        while (!queue.isEmpty() && task.targets.size() < task.requested) {
            var next = queue.remove();
            if (!seen.add(next) || next.distSqr(pos) > Math.pow(GeneralConfig.mineRadius(), 2)
                    || !world.allowed(next) || !bot.level().getBlockState(next).is(state.getBlock())
                    || !world.canBreak(next)) continue;
            task.targets.add(next.asLong());
            for (Direction face : Direction.Plane.HORIZONTAL) queue.add(next.relative(face));
            queue.add(next.above());
            queue.add(next.below());
        }
        if (task.targets.isEmpty() || task.targets.getFirst() != pos.asLong()) return "Bloco inseguro ou ausente";
        return null;
    }

    private static CompletableFuture<ToolResult> error(String reason) {
        return CompletableFuture.completedFuture(ToolResult.error(reason));
    }

    public void tick() {
        for (var run : List.copyOf(running.values())) {
            if (running.get(run.task.owner) != run) continue;
            int previous = run.task.progress;
            run.controller.tick(server);
            CompanionData.get(server).setDirty();
            if (!run.controller.isBusy()) {
                if (run.task.active()) {
                    run.task.state = State.FAILED;
                    run.task.reason = "Erro de execução. Confira o estado do mundo";
                }
                finish(run);
            } else if (previous != run.task.progress) {
                run.player.displayClientMessage(Component.literal("MINO " + run.task.progress + "/" + run.task.requested), true);
            }
        }
    }

    private void finish(Run run) {
        if (!running.remove(run.task.owner, run)) return;
        run.bot.working = false;
        run.bot.waitHere();
        var result = run.task.result();
        if (!run.player.isRemoved()) run.player.sendSystemMessage(Component.literal("MINO | " + result.message()));
        run.result.complete(result);
    }

    public boolean stop(ServerPlayer player, boolean pause) {
        var run = running.get(player.getUUID());
        if (run != null) {
            run.controller.stop("Interrompido pelo proprietário");
            if (pause) run.task.pause("Sessão encerrada. Valide a retomada.");
            finish(run);
            return true;
        }
        var bot = MineIOCompanion.find(player);
        if (bot != null) bot.waitHere();
        var task = CompanionData.get(server).entry(player.getUUID()).task;
        if (!pause && task != null && task.state == State.PAUSED) {
            task.state = State.CANCELLED;
            task.reason = "Cancelada pelo proprietário";
            CompanionData.get(server).setDirty();
            return true;
        }
        return bot != null;
    }

    public void shutdown() {
        for (var run : List.copyOf(running.values())) stop(run.player, true);
    }
}
