package dev.ctux.ynotfound;

import java.util.*;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.*;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.saveddata.SavedData;

// Only item IDs and quantities, never serialized stacks or component data.
final class LastSeen extends SavedData {
    static final Factory<LastSeen> FACTORY = new Factory<>(LastSeen::new, LastSeen::load);
    private final LinkedHashMap<String, CompoundTag> entries = new LinkedHashMap<>();

    private static LastSeen load(CompoundTag root, HolderLookup.Provider registries) {
        LastSeen data = new LastSeen();
        for (String key : root.getAllKeys()) data.entries.put(key, root.getCompound(key));
        data.prune();
        return data;
    }

    private void prune() {
        long cutoff = System.currentTimeMillis() - 86_400_000;
        entries.values().removeIf(tag -> tag.getLong("time") < cutoff);
        while (entries.size() > 4096) entries.pollFirstEntry();
    }

    @Override public CompoundTag save(CompoundTag root, HolderLookup.Provider registries) {
        prune();
        entries.forEach(root::put);
        return root;
    }

    private void update(String key, CompoundTag tag) {
        if (entries.remove(key) != null) setDirty();
        if (tag.isEmpty()) return;
        tag.putLong("time", System.currentTimeMillis());
        entries.put(key, tag);
        if (entries.size() > 4096) entries.pollFirstEntry();
        setDirty();
    }

    void logout(UUID team, ServerPlayer player, Sources sources) {
        var tag = new CompoundTag();
        var inventory = player.getInventory();
        for (int i = 0; i < inventory.getContainerSize(); i++) {
            if (!sources.slot(i)) continue;
            var stack = inventory.getItem(i);
            if (stack.isEmpty()) continue;
            String id = BuiltInRegistries.ITEM.getKey(stack.getItem()).toString();
            tag.putLong(id, tag.getLong(id) + stack.getCount());
        }
        tag.putString("sources", sources.historyKey());
        tag.putString("name", player.getGameProfile().getName());
        tag.putUUID("team", team);
        update(player.getUUID().toString(), tag);
    }

    void offline(UUID team, UUID member, String item, Stock.Result result, Sources sources) {
        var tag = entries.get(member.toString());
        if (tag != null && sources.historyKey().equals(tag.getString("sources")) && tag.hasUUID("team") && team.equals(tag.getUUID("team")))
            result.remember(tag.getString("name") + " (offline)", tag.getLong(item),
                System.currentTimeMillis() - tag.getLong("time"));
    }

    void store(String key, long count) {
        var tag = new CompoundTag();
        if (count > 0) tag.putLong("count", count);
        update(key, tag);
    }

    void unloaded(String key, String location, Stock.Result result) {
        var tag = entries.get(key);
        if (tag != null) result.remember(location + " (unloaded)", tag.getLong("count"),
            System.currentTimeMillis() - tag.getLong("time"));
    }
}
