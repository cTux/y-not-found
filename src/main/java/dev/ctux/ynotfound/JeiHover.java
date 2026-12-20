package dev.ctux.ynotfound;

import mezz.jei.api.IModPlugin;
import mezz.jei.api.JeiPlugin;
import mezz.jei.api.constants.VanillaTypes;
import mezz.jei.api.neoforge.NeoForgeTypes;
import mezz.jei.api.runtime.IJeiRuntime;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.fluids.FluidStack;

@JeiPlugin
public final class JeiHover implements IModPlugin {
    private static volatile IJeiRuntime runtime;

    @Override public ResourceLocation getPluginUid() {
        return ResourceLocation.fromNamespaceAndPath("ynotfound", "hover");
    }

    @Override public void onRuntimeAvailable(IJeiRuntime available) {
        runtime = available;
    }

    @Override public void onRuntimeUnavailable() {
        runtime = null;
    }

    static boolean typing() {
        var jei = runtime;
        return jei != null && jei.getIngredientListOverlay().hasKeyboardFocus();
    }

    static Object hovered() {
        var jei = runtime;
        if (jei == null) return null;
        var overlay = jei.getIngredientListOverlay().getIngredientUnderMouse()
            .or(() -> jei.getBookmarkOverlay().getIngredientUnderMouse());
        if (overlay.isPresent()) return key(overlay.get().getIngredient());

        var recipes = jei.getRecipesGui();
        return recipes.getIngredientUnderMouse(VanillaTypes.ITEM_STACK).map(JeiHover::key)
            .or(() -> recipes.getIngredientUnderMouse(NeoForgeTypes.FLUID_STACK).map(JeiHover::key))
            .orElse(null);
    }

    private static Object key(Object value) {
        if (value instanceof ItemStack item && !item.isEmpty()) return item.getItem();
        if (value instanceof FluidStack fluid && !fluid.isEmpty()) return fluid.getFluid();
        return null;
    }
}
