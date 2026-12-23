package com.minecopilot.companion;

import com.minecopilot.autonomy.AgentTask;
import com.minecopilot.config.GeneralConfig;
import com.minecopilot.tools.ToolContext;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.EventHooks;

import java.util.Comparator;
import java.util.UUID;

import static com.minecopilot.companion.CompanionTask.State;

/** One bounded operation per server tick. No worker or path survives a pause. */
final class CompanionActionExecutor implements AgentTask {
    private final ToolContext context;
    private final CompanionTask task;
    private final MineIOCompanion bot;
    private final ServerLevel level;
    private final CompanionInventory inventory;
    private final CompanionWorldObserver world;
    private final CompanionWorker worker;
    private final CompanionSkill skill;
    private boolean resuming;
    private UUID selected;
    private int stalled;
    private int replans;
    private Vec3 lastPosition;
    private float hardness;
    private BlockState breakingState;
    private ItemStack breakingTool = ItemStack.EMPTY;

    CompanionActionExecutor(ToolContext context, CompanionTask task, MineIOCompanion bot, CompanionInventory inventory, boolean resuming) {
        this.resuming = resuming;
        this.context = context;
        this.task = task;
        this.bot = bot;
        this.inventory = inventory;
        this.level = (ServerLevel) bot.level();
        world = new CompanionWorldObserver(level, bot, BlockPos.of(task.origin));
        worker = new CompanionWorker(level, bot);
        skill = CompanionSkill.find(task.skill);
        lastPosition = bot.position();
    }

    @Override public String name() { return task.skill; }
    @Override public String resultMessage() { return task.reason; }
    @Override public int timeoutTicks() {
        return 20 * (skill == CompanionSkill.MINE ? GeneralConfig.mineTime() : GeneralConfig.walkTime());
    }

    @Override
    public Status tick() {
        if (context.isCancelled()) {
            cancel("Interrompido pelo proprietário");
            return Status.FAILED;
        }
        if (!bot.isAlive() || !context.player().isAlive() || context.player().isRemoved()
                || context.player().level() != level || bot.level() != level || inventory.active != bot) {
            task.pause("Companheiro ou dono indisponível");
            return Status.FAILED;
        }
        if (!GeneralConfig.autonomyEnabled() || context.player().isSpectator()
                || (skill == CompanionSkill.MINE && !GeneralConfig.allowMining())) return fail("Ação desativada");
        if (++task.ticks > timeoutTicks()) return fail("Tempo esgotado");
        if (!world.allowed(bot.blockPosition()) || bot.isInLiquid() || bot.isOnFire()
                || bot.fallDistance > GeneralConfig.maxFall()) return fail("Ambiente inseguro");
        var path = bot.getNavigation().getPath();
        if (path != null && !path.isDone() && !world.routeSafe(path)) return fail("Rota ficou insegura");
        if (bot.onGround() && !world.safe(bot.blockPosition())) return fail("Piso ou espaço inseguro");
        task.state = State.EXECUTING;
        worker.setPos(bot.position());
        worker.setOnGround(bot.onGround());
        return switch (skill) {
            case WALK -> walk();
            case GATHER -> gather();
            case MINE -> mine();
        };
    }

    private Status walk() {
        BlockPos target = BlockPos.of(task.targets.getFirst());
        if (!world.safe(target)) return fail("Destino inseguro ou fora do raio");
        if (bot.blockPosition().equals(target) && bot.onGround()) {
            task.arrived = true;
            task.progress = 1;
            return complete();
        }
        return approach(target, false);
    }

    private Status approach(BlockPos target, boolean adjacent) {
        task.step = "aproximar";
        if (!world.allowed(target)) return fail("Fora da área de atuação");
        if (lastPosition.distanceToSqr(bot.position()) >= 0.04) {
            lastPosition = bot.position();
            stalled = 0;
        }
        if (++stalled > GeneralConfig.stall()) return fail("Sem progresso");
        var navigation = bot.getNavigation();
        if (!navigation.isDone()) return Status.RUNNING;
        if (replans++ > GeneralConfig.replans()) return fail("Sem rota segura");
        if (!adjacent && world.safe(target)) {
            var path = navigation.createPath(target, 0);
            if (world.routeSafe(path) && navigation.moveTo(path, 1.05)) return Status.RUNNING;
        }
        if (adjacent) {
            for (Direction face : Direction.Plane.HORIZONTAL) {
                var feet = target.relative(face);
                if (!world.safe(feet) || feet.equals(bot.blockPosition())) continue;
                var path = navigation.createPath(feet, 0);
                if (world.routeSafe(path) && navigation.moveTo(path, 1.05)) return Status.RUNNING;
            }
        }
        return fail("Sem rota segura");
    }

    private void stopMoving() {
        bot.getNavigation().stop();
        stalled = 0;
        replans = 0;
    }

    private boolean permitted(ItemEntity item) {
        return item.isAlive() && item.level() == level && world.allowed(item.blockPosition())
                && (item.getTarget() == null || item.getTarget().equals(bot.getUUID()));
    }

    private Status gather() {
        if (selected == null) {
            var item = level.getEntitiesOfClass(ItemEntity.class, bot.getBoundingBox().inflate(task.radius),
                    e -> permitted(e) && !e.hasPickUpDelay() && inGatherArea(e)
                            && (task.resource.isBlank() || task.resource.equals(itemId(e.getItem()))))
                    .stream().min(Comparator.comparingDouble(e -> e.distanceToSqr(bot))).orElse(null);
            if (item == null) return fail("Sem itens disponíveis na área");
            selected = item.getUUID();
        }
        if (!(level.getEntity(selected) instanceof ItemEntity item) || !inGatherArea(item)) {
            return fail("Item desapareceu ou saiu da área");
        }
        if (!task.resource.isBlank() && !task.resource.equals(itemId(item.getItem()))) return fail("Item mudou");
        return take(item, false);
    }

    private boolean inGatherArea(ItemEntity item) {
        return item.blockPosition().distSqr(world.origin()) <= task.radius * task.radius;
    }

    private static String itemId(ItemStack stack) {
        return BuiltInRegistries.ITEM.getKey(stack.getItem()).toString();
    }

    private Status take(ItemEntity item, boolean mining) {
        if (!permitted(item)) return fail("Item removido ou reservado");
        if (item.hasPickUpDelay()) {
            task.state = State.WAITING;
            task.step = "aguardar coleta";
            if (++stalled > GeneralConfig.stall()) return fail("Coleta bloqueada");
            return Status.RUNNING;
        }
        if (bot.distanceToSqr(item) > 2.25 || !world.visible(item.position().add(0, 0.1, 0), null)) {
            return approach(item.blockPosition(), false);
        }
        stopMoving();
        task.step = "transferir";
        var original = item.getItem().copy();
        if (EventHooks.fireItemPickupPre(item, worker).canPickup().isFalse() || !permitted(item)
                || item.hasPickUpDelay() || !ItemStack.matches(original, item.getItem()) || context.isCancelled()) {
            return fail("Coleta negada ou item alterado");
        }
        int limit = mining ? original.getCount() : Math.min(original.getCount(), task.requested - task.progress);
        int amount = Math.min(limit, inventory.capacity(original));
        if (amount <= 0) return fail("Inventário cheio");
        int before = inventory.countItem(original.getItem());
        var remainder = inventory.addItem(original.copyWithCount(amount));
        int inserted = amount - remainder.getCount();
        var left = original.copyWithCount(original.getCount() - inserted);
        item.setItem(left);
        if (left.isEmpty()) item.discard();
        int delta = inventory.countItem(original.getItem()) - before;
        if (delta != inserted || delta <= 0) return fail("Transferência divergente");
        resuming = false;
        task.received.merge(itemId(original), delta, Integer::sum);
        if (!mining) task.progress += delta;
        selected = null;
        EventHooks.fireItemPickupPost(item, worker, original);
        if (inserted < limit) return fail("Inventário cheio, restante no mundo");
        if (mining) {
            task.pendingDrops.removeFirst();
            if (task.pendingDrops.isEmpty()) task.collectedBlocks++;
        }
        if (task.progress == task.requested && task.pendingDrops.isEmpty()) return complete();
        return Status.RUNNING;
    }

    private Status mine() {
        if (!task.pendingDrops.isEmpty()) {
            var expected = task.pendingDrops.getFirst();
            if (!(level.getEntity(expected.id()) instanceof ItemEntity drop)) {
                return fail("Drop desapareceu antes da coleta");
            }
            if (!expected.item().equals(itemId(drop.getItem())) || drop.getItem().getCount() != expected.count()) {
                return fail("Drop alterado ou mesclado com outro item");
            }
            return take(drop, true);
        }
        if (task.progress >= task.targets.size()) return fail("Faltam blocos autorizados");
        var pos = BlockPos.of(task.targets.get(task.progress));
        var first = BlockPos.of(task.targets.getFirst());
        if (!world.canBreak(pos) || first.distSqr(pos) > Math.pow(GeneralConfig.mineRadius(), 2)
                || !level.mayInteract(worker, pos) || !level.mayInteract(context.player(), pos)) {
            return fail("Bloco ausente, protegido ou perigoso");
        }
        BlockState state = level.getBlockState(pos);
        if (!BuiltInRegistries.BLOCK.getKey(state.getBlock()).toString().equals(task.resource)) {
            return fail("O alvo mudou");
        }
        // Do not guess a random loot table. Reserve at least one free storage slot.
        if (inventory.getItems().subList(0, CompanionInventory.STORAGE).stream().noneMatch(ItemStack::isEmpty)) {
            return fail("Libere um espaço na mochila antes de minerar");
        }
        if (!inventory.equip(state)) return fail("Falta ferramenta adequada");
        if (bot.getEyePosition().distanceToSqr(pos.getCenter()) > 12.25 || !world.visible(pos.getCenter(), pos)) {
            hardness = 0;
            return approach(pos, true);
        }
        stopMoving();
        if (!bot.onGround()) return Status.RUNNING;
        task.step = "quebrar";
        var hand = inventory.getItem(CompanionInventory.HAND);
        if (breakingState != state || !ItemStack.matches(hand, breakingTool)) {
            hardness = 0;
            breakingTool = hand.copy();
            breakingState = state;
        }
        worker.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, hand.copy());
        if (!state.canHarvestBlock(level, pos, worker)) return fail("Ferramenta incompatível");
        float speed = state.getDestroyProgress(worker, level, pos);
        if (!(speed > 0)) return fail("Bloco não minerável");
        hardness += speed;
        if (hardness < 1) return Status.RUNNING;
        hardness = 0;
        if (context.isCancelled()) return fail("Interrompido");
        resuming = false;
        task.uncertain = true;
        boolean broken = worker.breakBlock(pos, inventory);
        if (!broken || !level.getBlockState(pos).isAir()) return fail("Quebra negada ou sem confirmação");
        task.progress++;
        for (var drop : worker.drops) {
            if (drop.isAlive() && level.getEntity(drop.getUUID()) == drop) task.pendingDrops.add(
                    new CompanionTask.Drop(drop.getUUID(), itemId(drop.getItem()), drop.getItem().getCount()));
            else return fail("Drop não confirmado no mundo");
        }
        task.uncertain = false;
        if (task.pendingDrops.isEmpty()) return fail("Bloco removido sem drops confirmados");
        return Status.RUNNING;
    }

    private Status complete() {
        if (!task.evidenceComplete()) {
            return fail("Resultado incompleto");
        }
        task.state = State.COMPLETED;
        task.reason = "Resultado confirmado";
        return Status.DONE;
    }

    private Status fail(String reason) {
        task.state = resuming ? State.PAUSED : State.FAILED;
        task.reason = reason;
        return Status.FAILED;
    }

    @Override public void cancel(String reason) {
        stopMoving();
        task.state = State.CANCELLED;
        task.reason = reason;
    }
}
