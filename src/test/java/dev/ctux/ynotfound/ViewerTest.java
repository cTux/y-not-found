package dev.ctux.ynotfound;

import java.lang.reflect.Proxy;
import java.util.Optional;
import java.util.function.BiFunction;
import me.shedaniel.rei.api.common.entry.EntryStack;
import mezz.jei.api.constants.VanillaTypes;
import mezz.jei.api.ingredients.ITypedIngredient;
import mezz.jei.api.neoforge.NeoForgeTypes;
import mezz.jei.api.runtime.IBookmarkOverlay;
import mezz.jei.api.runtime.IIngredientListOverlay;
import mezz.jei.api.runtime.IJeiRuntime;
import mezz.jei.api.runtime.IRecipesGui;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.fluids.FluidStack;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class ViewerTest {
    @BeforeAll static void bootstrap() {
        TestBootstrap.start();
    }

    @Test void jeiTracksFocusBookmarksAndRecipeChangesAcrossReloads() {
        var plugin = new JeiHover();
        var bucket = Items.WATER_BUCKET.getDefaultInstance();
        var water = new FluidStack(Fluids.WATER, 1000);
        Object[] hovered = {bucket, water, bucket};
        var list = stub(IIngredientListOverlay.class, (method, args) ->
            method.equals("hasKeyboardFocus") ? true : ingredient(hovered[0]));
        var bookmarks = stub(IBookmarkOverlay.class, (method, args) -> ingredient(hovered[1]));
        var recipes = stub(IRecipesGui.class, (method, args) -> {
            if (args[0] == VanillaTypes.ITEM_STACK && hovered[2] == bucket) return Optional.of(bucket);
            if (args[0] == NeoForgeTypes.FLUID_STACK && hovered[2] == water) return Optional.of(water);
            return Optional.empty();
        });
        plugin.onRuntimeAvailable(stub(IJeiRuntime.class, (method, args) -> switch (method) {
            case "getIngredientListOverlay" -> list;
            case "getBookmarkOverlay" -> bookmarks;
            case "getRecipesGui" -> recipes;
            default -> throw new AssertionError(method);
        }));
        try {
            assertTrue(JeiHover.typing());
            assertSame(Items.WATER_BUCKET, JeiHover.hovered());
            hovered[0] = null;
            assertSame(Fluids.WATER, JeiHover.hovered());
            hovered[1] = null;
            assertSame(Items.WATER_BUCKET, JeiHover.hovered());
            hovered[2] = water;
            assertSame(Fluids.WATER, JeiHover.hovered());
            hovered[2] = null;
            assertNull(JeiHover.hovered());
        } finally {
            plugin.onRuntimeUnavailable();
        }
        assertFalse(JeiHover.typing());
        assertNull(JeiHover.hovered());
    }

    @Test void reiDistinguishesBucketsFromFluidsAndSkipsUnsupportedEntries() {
        assertSame(Items.WATER_BUCKET, ReiHover.key(entry(Items.WATER_BUCKET.getDefaultInstance())));
        assertSame(Fluids.WATER, ReiHover.key(entry(dev.architectury.fluid.FluidStack.create(Fluids.WATER, 1000))));
        assertNull(ReiHover.key(entry("other")));
        assertNull(ReiHover.key(null));
    }

    private static EntryStack<?> entry(Object value) {
        return stub(EntryStack.class, (method, args) -> method.equals("isEmpty") ? false : value);
    }

    private static Optional<?> ingredient(Object value) {
        return Optional.ofNullable(value).map(v -> stub(ITypedIngredient.class, (method, args) -> v));
    }

    private static <T> T stub(Class<T> type, BiFunction<String, Object[], Object> handler) {
        return type.cast(Proxy.newProxyInstance(type.getClassLoader(), new Class<?>[]{type},
            (proxy, method, args) -> handler.apply(method.getName(), args)));
    }
}
