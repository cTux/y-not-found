package dev.ctux.ynotfound;

import dev.ctux.ynotfound.api.*;
import dev.ctux.ynotfound.api.RegisterSearchIntegrationsEvent.*;
import java.util.*;
import java.util.function.*;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.common.NeoForge;

final class Integrations implements Registrar {
    @FunctionalInterface
    interface Counter<T> {
        long count(T source, Carried.View view);
    }

    private final Map<String, Function<ServerPlayer, ClaimAccess>> claims = new LinkedHashMap<>();
    private final Readers<BlockEntity> blocks = new Readers<>("block");
    private final Readers<ItemStack> portable = new Readers<>("portable");
    private final Map<ResourceLocation, Counter<ServerPlayer>> equipment = new TreeMap<>();
    private final Set<String> customClaims = new HashSet<>();

    private final Set<String> reported = new HashSet<>();
    private UUID readerScope;
    private boolean frozen;
    private final boolean teams;

    static Integrations start() {
        var registry = new Integrations(ModList.get()::isLoaded);
        NeoForge.EVENT_BUS.post(new RegisterSearchIntegrationsEvent(registry));
        return registry.freeze();
    }

    Integrations(Predicate<String> loaded) {
        teams = loaded.test("ftbteams");
        if (loaded.test("embersteamsandclaims")) claims.put("embersteamsandclaims", p -> EmberAccess.find(p));
        if (loaded.test("ftbchunks")) claims.put("ftbchunks", p -> FtbAccess.find(p, true));
        if (loaded.test("openpartiesandclaims")) claims.put("openpartiesandclaims", p -> OpacAccess.find(p));
        if (loaded.test("cadmus")) claims.put("cadmus", p -> new CadmusAccess(p));
        if (loaded.test("flan")) claims.put("flan", p -> new FlanAccess(p));
        if (loaded.test("elements_claims")) claims.put("elements_claims", p -> new ElementsAccess(p));
        if (loaded.test("rysclaims")) claims.put("rysclaims", p -> RysAccess.find(p));
        if (loaded.test("holdfast_factions")) claims.put("holdfast_factions", p -> new HoldfastAccess(p));
        if (loaded.test("curios")) equipment.put(CURIOS, (player, search) ->
            search.bags().equipped(player));
        ClaimScan.registerDefaults(blocks.defaults);
        Carried.registerDefaults(portable.defaults);
    }

    Integrations freeze() {
        frozen = true;
        return this;
    }

    private <K,V> void add(Map<K,V> map, K id, V value) {
        if (frozen) throw new IllegalStateException("Search registration has closed");
        if (map.putIfAbsent(Objects.requireNonNull(id), Objects.requireNonNull(value)) != null)
            throw new IllegalArgumentException("Duplicate search integration " + id);
    }

    private static String validateNamespace(String id) {
        if (id.isEmpty() || !ResourceLocation.isValidNamespace(id) || id.equals("minecraft"))
            throw new IllegalArgumentException("Invalid integration namespace " + id);
        return id;
    }

    public void claims(String id, Function<ServerPlayer, ClaimAccess> provider) {
        if (Set.of("personal", "ftbteams", "standalone").contains(id))
            throw new IllegalArgumentException("Reserved provider " + id);
        add(claims, validateNamespace(id), provider);
        customClaims.add(id);
    }

    private <T> Counter<T> extension(String name, Reader<T> reader) {
        Objects.requireNonNull(reader);
        return (source, view) -> {
            try {
                return view.bags().readExtension(() -> reader.count(source, view));
            } catch (RuntimeException | LinkageError failure) {
                if (reported.add(name))
                    System.getLogger("ynotfound").log(System.Logger.Level.WARNING, "Failed inventory reader " + name, failure);
                view.bags().skipped++;
                return 0;
            }
        };
    }

    long stash(ClaimAccess access, Carried bags) {
        if (!bags.sources.has(Sources.Kind.STASH)) return 0;
        return extension("stash " + access.getClass().getName(), ClaimAccess::stash)
            .count(access, new Carried.View(bags, 0));
    }

    // Reject overlapping registrations in either order. A lookup never chains readers.
    private final class Readers<T> {
        private final String type;
        Readers(String type) { this.type = type; }

        final Map<String, Counter<T>> defaults = new HashMap<>();
        final Map<String, Counter<T>> namespaces = new TreeMap<>();
        final Map<ResourceLocation, Counter<T>> exact = new TreeMap<>();

        void register(String namespace, Reader<T> reader) {
            validateNamespace(namespace);
            if (defaults.containsKey(namespace) || exact.keySet().stream().anyMatch(id -> id.getNamespace().equals(namespace)))
                throw new IllegalArgumentException("Overlapping inventory reader for " + namespace);
            add(namespaces, namespace, extension(type + " " + namespace, reader));
            readerScope = null;
        }

        void register(ResourceLocation id, Reader<T> reader) {
            var mod = validateNamespace(id.getNamespace());
            if (id.getPath().isEmpty() || defaults.containsKey(mod) || namespaces.containsKey(mod))
                throw new IllegalArgumentException("Invalid or overlapping inventory reader for " + id);
            add(exact, id, extension(type + " " + id, reader));
            readerScope = null;
        }

        Counter<T> custom(ResourceLocation id) {
            return exact.getOrDefault(id, namespaces.get(id.getNamespace()));
        }

        boolean empty() { return namespaces.isEmpty() && exact.isEmpty(); }

        String scope() {
            return namespaces.keySet() + (exact.isEmpty() ? "" : "/" + exact.keySet());
        }
    }

    public void blocks(String id, Reader<BlockEntity> reader) { blocks.register(id, reader); }
    public void block(ResourceLocation id, Reader<BlockEntity> reader) { blocks.register(id, reader); }
    public void portable(String id, Reader<ItemStack> reader) { portable.register(id, reader); }
    public void portableItem(ResourceLocation id, Reader<ItemStack> reader) { portable.register(id, reader); }

    public void equipment(ResourceLocation id, Reader<ServerPlayer> reader) {
        if (CURIOS.equals(id)) throw new IllegalArgumentException("Reserved equipment id " + id);
        add(equipment, id, extension("equipment " + id, reader));
    }

    // Never combine independent grants, even when a selected provider fails.
    String provider(String configured) {
        if (configured != null) return claims.containsKey(configured) ? configured : "personal";
        if (claims.size() > 1) return "personal";
        if (!claims.isEmpty()) return claims.keySet().iterator().next();
        return teams ? "ftbteams" : "standalone";
    }

    Access.Grant resolve(ServerPlayer player, String configured) {
        var id = provider(configured);
        try {
            ClaimAccess access = switch (id) {
                case "personal" -> null;
                case "standalone" -> new Access.Standalone(player);
                case "ftbteams" -> FtbAccess.find(player, false);
                default -> claims.get(id).apply(player);
            };
            if (access != null && access.valid()) {
                var scope = customClaims.contains(id) ? "api/" + id : access.getClass().getSimpleName();
                return new Access.Grant(access, scope, Objects.requireNonNull(access.id()));
            }
        } catch (RuntimeException | LinkageError failure) {
            System.getLogger("ynotfound").log(System.Logger.Level.WARNING, "Unavailable claims mod " + id, failure);
        }
        return Access.personal(player);
    }

    String historyScope(UUID player, Sources sources) {
        if (blocks.empty() && portable.empty()) return "";
        // NBT keys have a byte limit. Keep one bounded, order-independent ID per reader set.
        if (readerScope == null) {
            var keys = "blocks=" + blocks.scope() + ";portable=" + portable.scope();
            readerScope = UUID.nameUUIDFromBytes(keys.getBytes(java.nio.charset.StandardCharsets.UTF_8));
        }
        return "api/" + player + "/" + sources.has(Sources.Kind.EXTENSIONS) + "/" + readerScope + "/";
    }

    Counter<BlockEntity> customBlock(ResourceLocation id) { return blocks.custom(id); }
    Counter<BlockEntity> defaultBlock(String namespace) { return blocks.defaults.get(namespace); }
    Counter<ItemStack> customPortable(ResourceLocation id) { return portable.custom(id); }
    Counter<ItemStack> defaultPortable(String namespace) { return portable.defaults.get(namespace); }

    static long checked(long amount) {
        if (amount < 0) throw new IllegalArgumentException("Negative search count");
        return amount;
    }

    private static final ResourceLocation CURIOS = ResourceLocation.parse("curios:equipment");

    void equipment(ServerPlayer owner, Carried bags, BiConsumer<String, Long> record) {
        equipment.forEach((id, reader) -> {
            if (!bags.sources.has(id.equals(CURIOS) ? Sources.Kind.CURIOS : Sources.Kind.EXTENSIONS)) return;
            try {
                long amount = checked(reader.count(owner, new Carried.View(bags, 0)));
                if (amount > 0) record.accept(id.equals(CURIOS) ? "Curios" : id.toString(), amount);
            } catch (RuntimeException | LinkageError unavailable) {
                bags.skipped++;
            }
        });
    }
}
