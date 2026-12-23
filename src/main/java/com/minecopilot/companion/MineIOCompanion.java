package com.minecopilot.companion;

import com.minecopilot.MineCopilot;
import com.minecopilot.config.GeneralConfig.Access;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.entity.EntityAttributeCreationEvent;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.nio.charset.StandardCharsets;
import java.util.UUID;
import java.util.function.Supplier;

/** Companheiro temporário. A navegação pertence ao robô, nunca ao jogador. */
public final class MineIOCompanion extends PathfinderMob {
    private static final DeferredRegister<EntityType<?>> TYPES =
            DeferredRegister.create(Registries.ENTITY_TYPE, MineCopilot.MOD_ID);
    public static final Supplier<EntityType<MineIOCompanion>> TYPE = TYPES.register("mino_ai",
            () -> EntityType.Builder.of(MineIOCompanion::new, MobCategory.MISC)
                    .sized(0.875F, 1.4375F).eyeHeight(1.0F).noSave().noSummon()
                    .build(MineCopilot.MOD_ID + ":mino_ai"));

    private UUID ownerId;
    private CompanionData.Entry record;
    private CompanionData data;
    boolean working;

    public boolean isOwner(Player player) {
        return player.getUUID().equals(ownerId);
    }

    public static MineIOCompanion find(ServerPlayer player) {
        var inventory = CompanionData.get(player.server).entry(player.getUUID()).inventory;
        var bot = inventory.active;
        return bot != null && bot.isAlive() && bot.level() == player.level() && bot.isOwner(player) ? bot : null;
    }

    public void waitHere() {
        record.following = false;
        data.setDirty();
        getNavigation().stop();
        setDeltaMovement(0, getDeltaMovement().y, 0);
    }

    @Override
    protected InteractionResult mobInteract(Player player, InteractionHand hand) {
        if (level().isClientSide) return InteractionResult.SUCCESS;
        if (!isOwner(player) || !record.inventory.stillValid(player)) return InteractionResult.FAIL;
        player.openMenu(new SimpleMenuProvider((id, inventory, who) -> new ChestMenu(
                MenuType.GENERIC_9x4, id, inventory, record.inventory, 4) {
                    @Override
                    protected net.minecraft.world.inventory.Slot addSlot(net.minecraft.world.inventory.Slot slot) {
                        if (!(slot.container instanceof CompanionInventory storage)) return super.addSlot(slot);
                        return super.addSlot(new net.minecraft.world.inventory.Slot(
                                storage, slot.getContainerSlot(), slot.x, slot.y) {
                            @Override public boolean mayPlace(net.minecraft.world.item.ItemStack stack) {
                                return storage.canPlaceItem(getContainerSlot(), stack);
                            }
                        });
                    }
                },
                Component.literal("MINO AI | 27 + 6")));
        return InteractionResult.CONSUME;
    }

    private MineIOCompanion(EntityType<? extends MineIOCompanion> type, Level level) {
        super(type, level);
        setPersistenceRequired();
    }

    public static void register(IEventBus bus) {
        TYPES.register(bus);
        NeoForge.EVENT_BUS.addListener(net.neoforged.bus.api.EventPriority.LOWEST, CompanionWorker::observeDrops);
        bus.addListener(MineIOCompanion::registerAttributes);
        NeoForge.EVENT_BUS.addListener(MineIOCompanion::registerCommands);
    }

    private static void registerAttributes(EntityAttributeCreationEvent event) {
        event.put(TYPE.get(), createMobAttributes()
                .add(Attributes.MOVEMENT_SPEED, 0.32)
                .add(Attributes.FOLLOW_RANGE, 32.0).build());
    }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
    }

    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();
        var owner = ownerId == null ? null : level().getPlayerByUUID(ownerId);
        if (owner == null || !owner.isAlive() || record == null || record.inventory.active != this) {
            discard();
            return;
        }
        if (record.position != blockPosition().asLong()) {
            record.position = blockPosition().asLong();
            data.setDirty();
        }
        if (working) return;
        getLookControl().setLookAt(owner, 30, 30);
        double distanceSquared = distanceToSqr(owner);
        if (!record.following || distanceSquared <= 4 || owner.isSpectator()) {
            getNavigation().stop();
        } else if (tickCount % 10 == 0 && (distanceSquared > 9 || !getNavigation().isDone())) {
            var world = new CompanionWorldObserver((net.minecraft.server.level.ServerLevel) level(), this, blockPosition());
            var path = world.allowed(owner.blockPosition()) ? getNavigation().createPath(owner, 1) : null;
            if (world.routeSafe(path)) getNavigation().moveTo(path, 1.15);
            else getNavigation().stop();
        }
    }

    private static void registerCommands(RegisterCommandsEvent event) {
        var command = Commands.literal("mineio").requires(source -> source.getEntity() instanceof ServerPlayer);
        // Global settings belong to the local single-player owner. Never expose writes to AI tools.
        var access = Commands.literal("acesso").requires(source ->
                source.getEntity() instanceof ServerPlayer owner && !owner.server.isDedicatedServer()
                && !owner.server.isPublished() && owner.server.isSingleplayerOwner(owner.getGameProfile()));
        access.executes(context -> {
            for (Access option : Access.values()) {
                context.getSource().sendSuccess(() -> Component.literal(option.label + " " +
                        (option.enabled() ? "ativada" : "desativada") + " | /mineio acesso " +
                        option.command + " ligar ou desligar"), false);
            }
            return 1;
        });
        for (Access option : Access.values()) {
            var setting = Commands.literal(option.command);
            for (boolean enable : new boolean[] {true, false}) {
                setting.then(Commands.literal(enable ? "ligar" : "desligar").executes(context -> {
                    var source = context.getSource();
                    try {
                        option.update(enable);
                    } catch (RuntimeException error) {
                        source.sendFailure(Component.literal("Falha ao salvar minecopilot-general.toml"));
                        return 0;
                    }
                    source.sendSuccess(() -> Component.literal(option.label +
                            (enable ? " ativada" : " desativada") + " neste perfil."), false);
                    return 1;
                }));
            }
            access.then(setting);
        }
        command.then(access);
        command.then(Commands.literal("parar").executes(context -> {
            var owner = context.getSource().getPlayerOrException();
            var service = com.minecopilot.ServerLifecycle.get(owner.server);
            boolean stopped = service != null && service.emergencyStop(owner);
            context.getSource().sendSuccess(() -> Component.literal(stopped ? "MINO interrompido." : "MINO inativo."), false);
            return stopped ? 1 : 0;
        }));
        command.then(Commands.literal("estado").executes(context -> {
            var owner = context.getSource().getPlayerOrException();
            var task = CompanionData.get(owner.server).entry(owner.getUUID()).task;
            context.getSource().sendSuccess(() -> Component.literal(task == null ? "Sem tarefa."
                    : task.id + " | " + task.result().message()), false);
            return 1;
        }));
        for (String action : new String[]{"chamar", "esperar", "seguir", "dispensar"}) {
            command.then(Commands.literal(action).executes(context ->
                    control(context.getSource(), context.getSource().getPlayerOrException(), action)));
        }
        event.getDispatcher().register(command);
    }

    static int control(CommandSourceStack source, ServerPlayer player, String action) {
        var level = player.serverLevel();
        UUID id = UUID.nameUUIDFromBytes(("minecopilot:mino_ai:" + player.getUUID())
                .getBytes(StandardCharsets.UTF_8));
        var data = CompanionData.get(player.server);
        var record = data.entry(player.getUUID());
        var companion = find(player);
        if (companion != null && companion.working) {
            source.sendFailure(Component.literal("Interrompa a tarefa com P antes de mover o MINO."));
            return 0;
        }
        if (action.equals("chamar")) {
            BlockPos spot = findSpot(player);
            if (spot == null) {
                source.sendFailure(Component.translatable("minecopilot.companion.no_space"));
                return 0;
            }
            if (companion == null) {
                companion = new MineIOCompanion(TYPE.get(), level);
                if (record.inventory.active != null) record.inventory.active.discard();
                companion.ownerId = player.getUUID();
                companion.data = data;
                companion.record = record;
                companion.setUUID(id);
                companion.moveTo(spot, player.getYRot(), 0);
                if (!level.addFreshEntity(companion)) {
                    source.sendFailure(Component.translatable("minecopilot.companion.failed"));
                    return 0;
                }
            } else {
                companion.getNavigation().stop();
                companion.teleportTo(spot.getX() + 0.5, spot.getY(), spot.getZ() + 0.5);

            }
            record.inventory.active = companion;
            record.following = record.task == null || record.task.state != CompanionTask.State.PAUSED;
            record.dimension = level.dimension().location().toString();
            record.position = spot.asLong();
            if (record.task != null && record.task.state == CompanionTask.State.PAUSED) {
                source.sendSuccess(() -> Component.literal("Tarefa pausada: " + record.task.reason), false);
            }
        } else if (companion == null) {
            source.sendFailure(Component.translatable("minecopilot.companion.absent"));
            return 0;
        } else if (action.equals("dispensar")) {
            companion.discard();
        } else {
            record.following = action.equals("seguir");
            if (!record.following) companion.getNavigation().stop();
        }
        data.setDirty();
        source.sendSuccess(() -> Component.translatable("minecopilot.companion." + action), false);
        return 1;
    }

    private static BlockPos findSpot(ServerPlayer player) {
        var level = player.serverLevel();
        for (BlockPos pos : BlockPos.withinManhattan(player.blockPosition(), 2, 1, 2)) {
            if (!level.hasChunkAt(pos) || !level.getWorldBorder().isWithinBounds(pos)) continue;
            var floor = level.getBlockState(pos.below());
            if (!floor.isFaceSturdy(level, pos.below(), Direction.UP) || floor.is(Blocks.MAGMA_BLOCK)) continue;
            if (!level.isEmptyBlock(pos) || !level.isEmptyBlock(pos.above())) continue;
            var box = TYPE.get().getDimensions().makeBoundingBox(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5);
            if (!box.intersects(player.getBoundingBox()) && level.noCollision(box)
                    && level.getEntities(player, box, entity -> entity.isAlive()).isEmpty()) {
                return pos.immutable();
            }
        }
        return null;
    }
}
