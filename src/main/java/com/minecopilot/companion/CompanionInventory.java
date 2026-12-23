package com.minecopilot.companion;

import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.EquipmentSlot;

import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;

/** Three storage rows, then hands, feet, legs, chest and head. Last three cells are locked. */
public final class CompanionInventory extends SimpleContainer {
    public static final int STORAGE = 27;
    public static final int HAND = STORAGE;
    private static final EquipmentSlot[] ARMOR = {
            EquipmentSlot.FEET, EquipmentSlot.LEGS, EquipmentSlot.CHEST, EquipmentSlot.HEAD
    };
    MineIOCompanion active;

    public CompanionInventory() {
        super(36);
    }

    @Override
    public boolean stillValid(Player player) {
        return active != null && active.isAlive() && active.level() == player.level()
                && active.isOwner(player) && active.distanceToSqr(player) <= 36;
    }

    @Override
    public boolean canPlaceItem(int slot, ItemStack stack) {
        if (slot < HAND + 2) return true;
        int index = slot - HAND - 2;
        return index < ARMOR.length && active != null && active.getEquipmentSlotForItem(stack) == ARMOR[index];
    }

    public int capacity(ItemStack stack) {
        int space = 0;
        for (int i = 0; i < STORAGE; i++) {
            var current = getItem(i);
            if (current.isEmpty() || ItemStack.isSameItemSameComponents(current, stack)) {
                space += Math.max(0, getMaxStackSize(stack) - current.getCount());
            }
        }
        return space;
    }

    @Override
    public boolean canAddItem(ItemStack stack) {
        return !stack.isEmpty() && capacity(stack) > 0;
    }

    @Override
    public ItemStack addItem(ItemStack stack) {
        ItemStack rest = stack.copy();
        for (int pass = 0; pass < 2; pass++) {
            for (int slot = 0; slot < STORAGE && !rest.isEmpty(); slot++) {
                ItemStack current = getItem(slot);
                if (current.isEmpty()) {
                    if (pass == 1) setItem(slot, rest.split(Math.min(rest.getCount(), getMaxStackSize(rest))));
                } else if (pass == 0 && ItemStack.isSameItemSameComponents(current, rest)) {
                    int amount = Math.min(rest.getCount(), getMaxStackSize(rest) - current.getCount());
                    if (amount > 0) {
                        current.grow(amount);
                        rest.shrink(amount);
                        setChanged();
                    }
                }
            }
        }
        return rest;
    }

    /** Select a tool without consuming anything from the owner's inventory. */
    public boolean equip(BlockState state) {
        int best = -1;
        float speed = 0;
        for (int slot = HAND + 1; slot >= 0; slot--) {
            ItemStack stack = getItem(slot);
            if (state.requiresCorrectToolForDrops() && !stack.isCorrectToolForDrops(state)) continue;
            float candidate = stack.getDestroySpeed(state);
            if (candidate > speed || (candidate == speed && slot == HAND)) {
                best = slot;
                speed = candidate;
            }
        }
        if (best < 0) return false;
        if (best != HAND) {
            var previous = getItem(HAND);
            setItem(HAND, getItem(best));
            setItem(best, previous);
        }
        return true;
    }
}
