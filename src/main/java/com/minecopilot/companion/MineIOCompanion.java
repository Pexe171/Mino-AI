package com.minecopilot.companion;

import com.minecopilot.MineCopilot;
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
    private boolean following = true;

    private MineIOCompanion(EntityType<? extends MineIOCompanion> type, Level level) {
        super(type, level);
        setPersistenceRequired();
    }

    public static void register(IEventBus bus) {
        TYPES.register(bus);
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
        if (owner == null || !owner.isAlive()) {
            discard();
            return;
        }
        getLookControl().setLookAt(owner, 30, 30);
        double distanceSquared = distanceToSqr(owner);
        if (!following || distanceSquared <= 4 || owner.isSpectator()) {
            getNavigation().stop();
        } else if (tickCount % 10 == 0 && (distanceSquared > 9 || !getNavigation().isDone())) {
            getNavigation().moveTo(owner, 1.15);
        }
    }

    private static void registerCommands(RegisterCommandsEvent event) {
        var command = Commands.literal("mineio").requires(source -> source.getEntity() instanceof ServerPlayer);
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
        var companion = level.getEntity(id) instanceof MineIOCompanion existing ? existing : null;
        if (action.equals("chamar")) {
            BlockPos spot = findSpot(player);
            if (spot == null) {
                source.sendFailure(Component.translatable("minecopilot.companion.no_space"));
                return 0;
            }
            if (companion == null) {
                companion = new MineIOCompanion(TYPE.get(), level);
                companion.ownerId = player.getUUID();
                companion.setUUID(id);
                companion.moveTo(spot, player.getYRot(), 0);
                if (!level.addFreshEntity(companion)) {
                    source.sendFailure(Component.translatable("minecopilot.companion.failed"));
                    return 0;
                }
            } else {
                companion.getNavigation().stop();
                companion.teleportTo(spot.getX() + 0.5, spot.getY(), spot.getZ() + 0.5);
                companion.following = true;
            }
        } else if (companion == null) {
            source.sendFailure(Component.translatable("minecopilot.companion.absent"));
            return 0;
        } else if (action.equals("dispensar")) {
            companion.discard();
        } else {
            companion.following = action.equals("seguir");
            if (!companion.following) companion.getNavigation().stop();
        }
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
