package dev.ctux.ynotfound;

import dev.ctux.ynotfound.mixin.SlotAccessor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.world.inventory.Slot;

final class HoveredSlot {
    static Slot read(Screen screen) {
        return ((SlotAccessor) screen).ynotfoundSlot();
    }
}
