package dev.ctux.ynotfound;

import java.util.*;
import dev.ctux.ynotfound.api.InventorySearch;
import dev.ctux.ynotfound.Integrations.Counter;
import net.minecraft.world.level.material.Fluid;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;

import static dev.ctux.ynotfound.Sources.Kind.*;
import net.minecraft.core.component.DataComponents;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.*;
import net.neoforged.fml.ModList;
import net.p3pp3rf1y.sophisticatedbackpacks.backpack.BackpackItem;
import net.p3pp3rf1y.sophisticatedbackpacks.backpack.wrapper.BackpackWrapper;
import top.theillusivec4.curios.api.CuriosApi;

import net.minecraft.world.Container;
import net.neoforged.neoforge.items.IItemHandler;
import net.mehvahdjukaar.supplementaries.common.items.components.QuiverContent;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;

final class Carried {
    record View(Carried bags, int depth) implements InventorySearch {
        public UUID requester() { return bags.requester; }
        public Item item() { return bags.target.item(); }
        public Fluid fluid() { return bags.target.fluid(); }
        public long count(ItemStack stack) { return bags.countStack(stack, depth); }
        public long count(Container container) { return bags.count(container, depth); }
        public long count(IItemHandler slots) { return bags.count(slots, depth); }
        public long count(IFluidHandler tanks) { return fluid() == null ? 0 : bags.target.count(tanks); }
        public boolean first(String namespace, UUID id) { return bags.first(namespace, id); }
    }

    private static class Defaults {
        static final Integrations REGISTRY = new Integrations(id -> false).freeze();
    }
    final Integrations integrations;
    final Sources sources;
    final UUID requester;
    private record Storage(String namespace, UUID id) {}
    private record Channel(Object instance) {
        @Override public boolean equals(Object other) {
            return other instanceof Channel channel && instance == channel.instance;
        }
        @Override public int hashCode() { return System.identityHashCode(instance); }
    }

    // Both forms of storage identity participate in the same nested rollback.
    private final LinkedHashSet<Object> references = new LinkedHashSet<>();
    boolean first(String mod, UUID id) { return id != null && references.add(new Storage(mod, id)); }
    boolean firstChannel(Object instance) { return instance != null && references.add(new Channel(instance)); }

    // A failed add-on must not consume a store that another reader can still count.
    long readExtension(java.util.function.LongSupplier reader) {
        int before = references.size();
        try {
            return Integrations.checked(reader.getAsLong());
        } catch (RuntimeException | LinkageError failure) {
            while (references.size() > before) references.removeLast();
            throw failure;
        }
    }

    int skipped;
    final SearchTarget target;
    private final DataComponentType<?> quiver;
    private final boolean backpacksLoaded;

    Carried(SearchTarget target) {
        this(target, Sources.defaults());
    }

    Carried(SearchTarget target, Sources sources) {
        this(target, sources, (UUID) null);
    }

    Carried(SearchTarget target, Sources sources, UUID requester) {
        this(target, sources, requester, Defaults.REGISTRY);
    }

    Carried(SearchTarget target, Sources sources, UUID requester, Integrations integrations) {
        this(target, sources, requester, integrations, BuiltInRegistries.DATA_COMPONENT_TYPE.get(ResourceLocation.parse("supplementaries:quiver_content")));
    }

    Carried(SearchTarget target, DataComponentType<?> quiver) {
        this(target, Sources.defaults(), null, Defaults.REGISTRY, quiver);
    }

    private Carried(SearchTarget target, Sources sources, UUID requester, Integrations integrations, DataComponentType<?> quiver) {
        this.integrations = integrations;
        this.requester = requester;
        this.sources = sources;
        this.target = target;
        this.quiver = quiver;
        var mods = ModList.get();
        this.backpacksLoaded = mods != null && mods.isLoaded("sophisticatedbackpacks");
    }

    long personal(ServerPlayer player) {
        var inv = player.getInventory();
        long n = 0;
        for (int i = 0; i < inv.getContainerSize(); i++)
            if (sources.slot(i)) n += countStack(inv.getItem(i), 0);
        return n;
    }

    long equipped(ServerPlayer player) {
        long n = 0;
        if (sources.has(CURIOS)) {
            var equipment = CuriosApi.getCuriosInventory(player).orElse(null);
            if (equipment != null) n += count(equipment.getEquippedCurios(), 0);
        }
        return n;
    }

    long count(Container container) { return count(container, 0); }

    long count(Container container, int depth) {
        int slots = container.getContainerSize();
        if (slots > 4096) throw new IllegalArgumentException("Oversized container");
        long n = 0;
        for (int i = 0; i < slots; i++)
            n += countStack(container.getItem(i), depth);
        return n;
    }

    long count(IItemHandler handler, int depth) {
        int slots = handler.getSlots();
        if (slots > 4096) throw new IllegalArgumentException("Oversized handler");
        long n = 0;
        for (int i = 0; i < slots; i++)
            n += countStack(handler.getStackInSlot(i), depth);
        return n;
    }

    long stacks(List<?> slots, int depth) {
        if (slots.size() > 4096) throw new IllegalArgumentException("Oversized inventory");
        long n = 0;
        for (var slot : slots) n += countStack((ItemStack) slot, depth);
        return n;
    }

    long countStack(ItemStack stack, int depth) {
        if (stack.isEmpty()) return 0;
        try {
            if (target.item() != null && (!sources.has(NESTED) || depth >= sources.depth()))
                return target.count(stack);
            return readStack(stack, depth, BuiltInRegistries.ITEM.getKey(stack.getItem()));
        } catch (RuntimeException | LinkageError unavailable) {
            skipped++;
            return 0;
        }
    }

    long readStack(ItemStack stack, int depth, ResourceLocation id) {
        String mod = id.getNamespace();
        var custom = integrations.customPortable(id);
        boolean linked = custom != null || mod.equals("tankstorage") || mod.equals("bankstorage") || mod.equals("enderstorage");
        long direct = target.fluid() != null && (linked || !sources.has(FLUIDS)
            || !portableEnabled(mod, id.getPath())) ? 0 : target.count(stack);
        try {
            return Math.addExact(direct, contents(stack, depth, id, custom));
        } catch (RuntimeException | LinkageError unavailable) {
            skipped++;
            return direct;
        }
    }

    private boolean portableEnabled(String mod, String path) {
        return switch (mod) {
            case "bankstorage" -> sources.has(BANK);
            case "toms_storage" -> sources.has(TOMS);
            case "refinedstorage" -> sources.has(RS);
            case "ae2" -> sources.has(AE);
            case "megacells" -> sources.has(MEGA);
            case "modern_industrialization" -> sources.has(MI);
            case "cookingforblockheads" -> sources.has(KITCHEN);
            case "oritech" -> sources.has(ORITECH);
            case "ironchest", "ironchests" -> sources.has(IRON);
            case "industrialforegoing" -> sources.has(INDUSTRIAL);
            case "tankstorage" -> sources.has(TANK);
            case "travelertoolbelt" -> sources.has(BELT);
            case "travelersbackpack" -> sources.has(TRAVELER);
            case "dankstorage" -> sources.has(DANK);
            case "immersiveengineering" -> sources.has(ENGINEERING);
            case "mekanism" -> sources.has(MEKANISM) && !path.contains("qio");
            case "create" -> sources.has(CREATE);
            case "farmersdelight" -> sources.has(FARMERS);
            case "ars_nouveau" -> sources.has(ARS);
            case "botania" -> sources.has(BOTANIA);
            case "functionalstorage" -> sources.has(FUNCTIONAL);
            case "storagedrawers" -> sources.has(DRAWERS);
            case "sophisticatedbackpacks" -> sources.has(BACKPACKS);
            case "sophisticatedstorage" -> sources.has(SOPHISTICATED);
            case "supplementaries" -> sources.has(path.contains("quiver") ? QUIVERS : SUPPLEMENTARIES);
            case "enderstorage" -> sources.has(CHANNELS);
            case "yigd", "lootr" -> false;
            default -> true;
        };
    }

    long contents(ItemStack stack, int depth) {
        var id = BuiltInRegistries.ITEM.getKey(stack.getItem());
        return contents(stack, depth, id, integrations.customPortable(id));
    }

    private long contents(ItemStack stack, int depth, ResourceLocation key, Counter<ItemStack> custom) {
        if (!sources.has(NESTED) || depth >= sources.depth() || stack.isEmpty() || stack.has(DataComponents.LOCK)
            || stack.has(DataComponents.CONTAINER_LOOT)) return 0;
        String mod = key.getNamespace();
        if (!portableEnabled(mod, key.getPath())) return 0;
        var reader = custom != null ? custom : integrations.defaultPortable(mod);
        if (reader != null) {
            if (custom != null && !sources.has(EXTENSIONS)) return 0;
            return Integrations.checked(reader.count(stack, new View(this, depth + 1)));
        }
        return components(stack, depth + 1);
    }

    static void registerDefaults(Map<String, Counter<ItemStack>> readers) {
        readers.put("bankstorage", (stack, view) -> Portable.bank(stack, view.bags(), view.depth()));
        readers.put("tankstorage", (stack, view) -> Portable.tank(stack, view.bags()));
        readers.put("travelertoolbelt", (stack, view) -> Portable.belt(stack, view.bags(), view.depth()));
        for (var mod : List.of("sophisticatedbackpacks", "supplementaries"))
            readers.put(mod, (stack, view) -> view.bags().components(stack, view.depth()));
        readers.put("enderstorage", (stack, view) ->
            BuiltInRegistries.ITEM.getKey(stack.getItem()).getPath().equals("ender_pouch")
                ? Channels.pouch(stack, view.bags(), view.depth())
                : view.bags().components(stack, view.depth()));
        for (var mod : List.of("travelersbackpack", "dankstorage")) readers.put(mod, (stack, view) -> {
            if (view.item() != null) {
                var slots = stack.copy().getCapability(net.neoforged.neoforge.capabilities.Capabilities.ItemHandler.ITEM);
                if (slots != null) return view.count(slots);
            }
            return view.bags().components(stack, view.depth());
        });
    }

    private long components(ItemStack stack, int depth) {
        var bundle = stack.get(DataComponents.BUNDLE_CONTENTS);
        if (bundle != null) return sources.has(BUNDLES) ? nested(bundle.items(), depth) : 0;
        var container = stack.get(DataComponents.CONTAINER);
        if (backpacksLoaded && stack.getItem() instanceof BackpackItem) {
            if (!sources.has(BACKPACKS)) return 0;
            var bag = BackpackWrapper.fromStack(stack);
            if (bag.getLinkedStorageEndpoint().isPresent()) return 0;
            var id = bag.getContentsUuid();
            if (id.isEmpty() || !first("sophisticatedbackpacks", id.get())) return 0;
            return count(bag.getInventoryHandler(), depth);
        }
        if (quiver != null && stack.get(quiver) instanceof QuiverContent arrows)
            return sources.has(QUIVERS) ? nested(arrows.getContentUnsafe(), depth) : 0;
        if (!sources.has(stack.getItem() instanceof BlockItem b && b.getBlock() instanceof net.minecraft.world.level.block.ShulkerBoxBlock ? SHULKERS : PORTABLE)) return 0;
        return container == null ? 0 : nested(container.nonEmptyItems(), depth);
    }

    private long nested(Iterable<ItemStack> stacks, int depth) {
        long n = 0;
        for (var stack : stacks) n += countStack(stack, depth);
        return n;
    }
}
