package dev.ctux.ynotfound;

import dev.ctux.ynotfound.api.*;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.Container;
import net.minecraft.world.item.*;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BarrelBlockEntity;
import net.neoforged.bus.api.BusBuilder;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class IntegrationsTest {
    static { TestBootstrap.start(); }
    private final UUID player = UUID.randomUUID();
    private final Integrations registry = new Integrations(id -> false);

    record Team(UUID id) implements ClaimAccess {
        public Collection<UUID> members() { return List.of(id); }
        public boolean valid() { return true; }
    }

    private Carried bags(Sources sources) {
        var target = SearchTarget.resolve(ResourceLocation.parse("minecraft:bone"), false);
        return new Carried(target, sources, player, registry);
    }

    @Test void publicEventSelectsOneAuthorityAndSeparatesHistory() {
        var bus = BusBuilder.builder().build();
        bus.addListener((RegisterSearchIntegrationsEvent event) ->
            event.registrar().claims("myclaims", requester -> new Team(player)));
        bus.post(new RegisterSearchIntegrationsEvent(registry));
        assertEquals("myclaims", registry.provider(null));
        var grant = registry.resolve(null, null);
        assertFalse(grant.access().allowed(null));
        registry.claims("another", requester -> new Team(player));
        assertEquals("personal", registry.provider(null));
        assertEquals("personal", registry.provider("missing"));
        assertEquals(grant.historyId(), registry.resolve(null, "myclaims").historyId());
        assertNotEquals(grant.historyId(), registry.resolve(null, "another").historyId());
        assertThrows(IllegalArgumentException.class, () -> registry.claims("myclaims", p -> null));
        registry.freeze();
        assertThrows(IllegalStateException.class, () -> registry.blocks("late", (be, search) -> 0));
    }

    @Test void explicitReaderIsExclusiveAndRespectsSettingsAndEndpointExclusions() {
        var barrel = new BarrelBlockEntity(BlockPos.ZERO, Blocks.BARREL.defaultBlockState());
        barrel.setItem(0, new ItemStack(Items.BONE, 6));
        registry.blocks("example", (entity, search) -> {
            assertEquals(player, search.requester());
            assertSame(Items.BONE, search.item());
            assertNull(search.fluid());
            return search.count((Container) entity);
        });
        var settings = Sources.defaults();
        var disabled = settings.without(Sources.Kind.EXTENSIONS);
        assertEquals(6, ClaimScan.read(barrel, ResourceLocation.parse("example:box"), bags(settings)));
        assertEquals(0, ClaimScan.read(barrel, ResourceLocation.parse("example:box"), bags(disabled)));
        assertEquals(0, ClaimScan.read(barrel, ResourceLocation.parse("example:remote_proxy"), bags(settings)));
        assertNotEquals(registry.historyScope(player, settings), registry.historyScope(player, disabled));
        assertNotEquals(registry.historyScope(player, settings), registry.historyScope(UUID.randomUUID(), settings));
        assertThrows(IllegalArgumentException.class, () -> registry.blocks("ae2", (be, search) -> 1));
        assertThrows(IllegalArgumentException.class, () -> registry.blocks("minecraft", (be, search) -> 1));
    }

    @Test void equipmentFailuresAreIsolatedAndSharedStoresAreCountedOnce() {
        registry.equipment(ResourceLocation.parse("example:bad"), (owner, search) -> -1);
        registry.equipment(ResourceLocation.parse("example:missing"), (owner, search) -> { throw new NoClassDefFoundError(); });
        registry.portable("example", (stack, search) ->
            search.first("example", player) ? search.count(new ItemStack(Items.BONE, 8)) : 0);
        registry.equipment(ResourceLocation.parse("example:pouch"), (owner, search) ->
            search.first("example", player) ? 8 : 0);
        var bags = bags(Sources.defaults());
        assertEquals(8, bags.readStack(new ItemStack(Items.BUNDLE), 0, ResourceLocation.parse("example:pouch")));
        var hits = new HashMap<String, Long>();
        registry.equipment(null, bags, hits::put);
        assertTrue(hits.isEmpty());
        assertEquals(2, bags.skipped);
        registry.equipment(null, bags(Sources.defaults().without(Sources.Kind.EXTENSIONS)), (id, n) -> fail(id));
    }

    @Test void exactReadersDoNotTakeOverSiblingsOrAllowOverlaps() {
        var id = ResourceLocation.parse("example:box");
        var sibling = ResourceLocation.parse("example:other");
        var barrel = new BarrelBlockEntity(BlockPos.ZERO, Blocks.BARREL.defaultBlockState());
        registry.block(id, (block, search) -> 7);
        var bags = bags(Sources.defaults());
        assertEquals(7, ClaimScan.read(barrel, id, bags));
        assertEquals(0, ClaimScan.read(barrel, sibling, bags));
        registry.block(sibling, (block, search) -> 5);
        assertEquals(5, ClaimScan.read(barrel, sibling, bags));
        assertThrows(IllegalArgumentException.class, () -> registry.blocks("example", (b, s) -> 0));
        assertThrows(IllegalArgumentException.class, () -> registry.block(id, (b, s) -> 0));
        registry.portable("example", (item, search) -> 1);
        assertThrows(IllegalArgumentException.class, () -> registry.portableItem(id, (item, search) -> 0));
        assertThrows(IllegalArgumentException.class, () ->
            registry.block(ResourceLocation.parse("ae2:drive"), (b, s) -> 1));
    }

    @Test void failedPortableKeepsOuterStackAndReleasesBackingStore() {
        var id = ResourceLocation.parse("example:pouch");
        registry.portableItem(id, (item, search) -> {
            assertTrue(search.first("example", player));
            throw new NoClassDefFoundError("optional library");
        });
        var bags = bags(Sources.defaults());
        var stack = new ItemStack(Items.BONE, 3);
        assertEquals(3, bags.readStack(stack, 0, id));
        assertEquals(1, bags.skipped);
        assertTrue(bags.first("example", player));
        assertEquals(3, bags.readStack(stack, 0, ResourceLocation.parse("example:other")));
        assertEquals(3, bags.readStack(stack, bags.sources.depth(), id));
        assertEquals(1, bags.skipped);
    }

    @Test void brokenStashIsSkippedAndDisabledStashIsNeverCalled() {
        var stash = new ClaimAccess.Personal() {
            public net.minecraft.server.level.ServerPlayer player() { return null; }
            public long stash(InventorySearch search) { throw new IllegalStateException("offline"); }
        };
        var bags = bags(Sources.defaults());
        assertEquals(0, registry.stash(stash, bags));
        assertEquals(1, bags.skipped);
        var disabled = bags(Sources.defaults().without(Sources.Kind.STASH));
        assertEquals(0, registry.stash(stash, disabled));
        assertEquals(0, disabled.skipped);
    }

    @Test void nestedFailuresReleaseOnlyNewIdentityAndUuidReservations() {
        var bags = bags(Sources.defaults());
        Object existing = new String("shared");
        Object nested = new String("shared");
        Object other = new Object();
        assertTrue(bags.firstChannel(existing));
        assertThrows(IllegalStateException.class, () -> bags.readExtension(() -> {
            assertTrue(bags.firstChannel(nested));
            assertTrue(bags.first("outer", player));
            assertThrows(IllegalArgumentException.class, () -> bags.readExtension(() -> {
                assertTrue(bags.firstChannel(other));
                assertTrue(bags.first("inner", player));
                return -1;
            }));
            assertFalse(bags.firstChannel(nested));
            assertTrue(bags.firstChannel(other));
            assertTrue(bags.first("inner", player));
            throw new IllegalStateException("failed after child read");
        }));
        assertFalse(bags.firstChannel(existing));
        assertTrue(bags.firstChannel(nested));
        assertTrue(bags.firstChannel(other));
        assertTrue(bags.first("outer", player));
        assertTrue(bags.first("inner", player));
    }

    @Test void historyScopeStaysBoundedAndIndependentOfRegistrationOrder() {
        var reversed = new Integrations(id -> false);
        var sources = Sources.defaults();
        for (int i = 0; i < 2500; i++) {
            registry.block(ResourceLocation.parse("example:long_storage_registry_id_" + i), (b, s) -> 0);
            reversed.block(ResourceLocation.parse("example:long_storage_registry_id_" + (2499 - i)), (b, s) -> 0);
        }
        String scope = registry.historyScope(player, sources);
        assertTrue(scope.length() < 128);
        assertEquals(scope, reversed.historyScope(player, sources));
        registry.portableItem(ResourceLocation.parse("example:pouch"), (item, search) -> 0);
        assertNotEquals(scope, registry.historyScope(player, sources));
    }
}
