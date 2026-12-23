package com.minecopilot.companion;

import com.mojang.authlib.GameProfile;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.event.level.BlockDropsEvent;

import java.util.ArrayList;
import java.util.List;

/** Server-side adapter for Minecraft hooks that require a player. Never uses the human profile. */
final class CompanionWorker extends FakePlayer {
    final List<ItemEntity> drops = new ArrayList<>();
    private BlockPos breaking;

    CompanionWorker(ServerLevel level, MineIOCompanion bot) {
        super(level, new GameProfile(bot.getUUID(), "[MINO]"));
        gameMode.changeGameModeForPlayer(GameType.SURVIVAL);
    }

    static void observeDrops(BlockDropsEvent event) {
        if (event.getBreaker() instanceof CompanionWorker worker && event.getPos().equals(worker.breaking)) {
            worker.drops.addAll(event.getDrops());
        }
    }

    boolean breakBlock(BlockPos target, CompanionInventory inventory) {
        drops.clear();
        breaking = target;
        setItemInHand(InteractionHand.MAIN_HAND, inventory.getItem(CompanionInventory.HAND).copy());
        try {
            return gameMode.destroyBlock(target);
        } finally {
            inventory.setItem(CompanionInventory.HAND, getMainHandItem());
            setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
            breaking = null;
        }
    }
}
