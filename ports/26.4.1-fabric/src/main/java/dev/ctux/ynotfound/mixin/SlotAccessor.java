package dev.ctux.ynotfound.mixin;

import net.minecraft.client.gui.components.inventory.SlotWidget;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.world.inventory.Slot;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(AbstractContainerScreen.class)
public interface SlotAccessor {
    @Invoker("getHoveredSlot") SlotWidget ynotfoundHoveredWidget();

    default Slot ynotfoundSlot() {
        var widget = ynotfoundHoveredWidget();
        return widget == null ? null : widget.slot();
    }
}
