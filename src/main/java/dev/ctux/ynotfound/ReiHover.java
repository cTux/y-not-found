package dev.ctux.ynotfound;

import dev.architectury.fluid.FluidStack;
import me.shedaniel.rei.RoughlyEnoughItemsCoreClient;
import me.shedaniel.rei.api.client.REIRuntime;
import me.shedaniel.rei.api.client.gui.screen.DisplayScreen;
import me.shedaniel.rei.api.client.gui.widgets.Slot;
import me.shedaniel.rei.api.client.gui.widgets.Widget;
import me.shedaniel.rei.api.client.gui.widgets.Widgets;
import me.shedaniel.rei.api.client.overlay.OverlayListWidget;
import me.shedaniel.rei.api.client.overlay.ScreenOverlay;
import me.shedaniel.rei.api.client.registry.screen.ScreenRegistry;
import me.shedaniel.rei.api.common.entry.EntryStack;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.world.item.ItemStack;

final class ReiHover {
    private static boolean overlayVisible(Screen screen) {
        return REIRuntime.getInstance().isOverlayVisible() && !RoughlyEnoughItemsCoreClient.shouldReturn(screen);
    }

    static boolean typing(Screen screen) {
        return overlayVisible(screen) && REIRuntime.getInstance().getSearchTextField().isFocused();
    }

    static Object hovered(Screen screen) {
        if (overlayVisible(screen)) {
            var key = REIRuntime.getInstance().getOverlay().map(ReiHover::overlayKey).orElse(null);
            if (key != null) return key;
        }
        // REI's default screen provider only checks vanilla container slots.
        var mouse = Widget.mouse();
        if (screen instanceof DisplayScreen) {
            for (Slot slot : Widgets.<Slot>walk(screen.children(), Slot.class::isInstance)) {
                if (slot.containsMouse(mouse)) return key(slot.getCurrentEntry());
            }
        }
        return key(ScreenRegistry.getInstance().getFocusedStack(screen, mouse));
    }

    private static Object overlayKey(ScreenOverlay overlay) {
        var entry = key(overlay.getEntryList().getFocusedStack());
        if (entry != null) return entry;
        return key(overlay.getFavoritesList().map(OverlayListWidget::getFocusedStack).orElse(null));
    }

    static Object key(EntryStack<?> entry) {
        if (entry == null || entry.isEmpty()) return null;
        var value = entry.getValue();
        if (value instanceof ItemStack item && !item.isEmpty()) return item.getItem();
        if (value instanceof FluidStack fluid && !fluid.isEmpty()) return fluid.getFluid();
        return null;
    }
}
