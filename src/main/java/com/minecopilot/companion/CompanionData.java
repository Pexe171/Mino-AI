package com.minecopilot.companion;

import com.minecopilot.util.Json;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.level.saveddata.SavedData;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** Single authoritative inventory per owner across all dimensions of one save. */
public final class CompanionData extends SavedData {
    public static final class Entry {
        public final CompanionInventory inventory = new CompanionInventory();
        public CompanionTask task;
        boolean following = true;
        String dimension = "";
        long position;
    }

    private final Map<UUID, Entry> entries = new HashMap<>();

    public static CompanionData get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(
                new Factory<>(CompanionData::new, CompanionData::load), "minecopilot_companions");
    }

    public Entry entry(UUID owner) {
        return entries.computeIfAbsent(owner, id -> {
            Entry entry = new Entry();
            entry.inventory.addListener(changed -> setDirty());
            setDirty();
            return entry;
        });
    }

    public static CompanionData load(CompoundTag root, HolderLookup.Provider registries) {
        var data = new CompanionData();
        if (root.getInt("Version") != 1) throw new IllegalArgumentException("Unsupported companion data");
        for (String key : root.getCompound("Owners").getAllKeys()) {
            UUID owner = UUID.fromString(key);
            CompoundTag tag = root.getCompound("Owners").getCompound(key);
            Entry entry = data.entry(owner);
            ContainerHelper.loadAllItems(tag, entry.inventory.getItems(), registries);
            entry.following = tag.getBoolean("Following");
            entry.dimension = tag.getString("Dimension");
            entry.position = tag.getLong("Position");
            if (tag.contains("Task", Tag.TAG_STRING)) {
                var task = Json.COMPACT.fromJson(tag.getString("Task"), CompanionTask.class);
                if (!owner.equals(task.owner)) throw new IllegalArgumentException("Invalid task owner");
                if (task.active()) task.pause("Mundo reiniciado. Revalide antes de retomar.");
                entry.task = task;
            }
        }
        return data;
    }

    @Override
    public CompoundTag save(CompoundTag root, HolderLookup.Provider registries) {
        root.putInt("Version", 1);
        CompoundTag owners = new CompoundTag();
        entries.forEach((owner, entry) -> {
            var tag = new CompoundTag();
            ContainerHelper.saveAllItems(tag, entry.inventory.getItems(), registries);
            tag.putBoolean("Following", entry.following);
            tag.putString("Dimension", entry.dimension);
            tag.putLong("Position", entry.position);
            if (entry.task != null) tag.putString("Task", Json.COMPACT.toJson(entry.task));
            owners.put(owner.toString(), tag);
        });
        root.put("Owners", owners);
        return root;
    }
}
