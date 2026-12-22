package dev.ctux.ynotfound;

import dev.ctux.ynotfound.mixin.SlotAccessor;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenKeyboardEvents;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.core.registries.BuiltInRegistries;

public final class FabricKeys implements ClientModInitializer {
    public void onInitializeClient() {
        var search = KeyMappingHelper.registerKeyMapping(new KeyMapping("key.ynotfound.search",
            'Y', KeyMapping.Category.INVENTORY));
        ScreenEvents.AFTER_INIT.register((client, screen, width, height) -> {
            if (!(screen instanceof AbstractContainerScreen<?>)) return;
            ScreenKeyboardEvents.allowKeyPress(screen).register((current, key) -> {
                if (!search.matches(key) || current.getFocused() instanceof EditBox) return true;
                var slot = ((SlotAccessor) current).ynotfoundSlot();
                var connection = client.getConnection();
                if (slot == null || !slot.hasItem() || connection == null) return true;
                connection.sendCommand("ynotfound " + BuiltInRegistries.ITEM.getKey(slot.getItem().getItem()));
                return false;
            });
        });
    }
}
