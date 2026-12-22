package dev.ctux.ynotfound;

import dev.ctux.ynotfound.mixin.SlotAccessor;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenKeyboardEvents;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.core.registries.BuiltInRegistries;
import org.lwjgl.glfw.GLFW;

public final class FabricKeys implements ClientModInitializer {
    public void onInitializeClient() {
        var search = KeyBindingHelper.registerKeyBinding(new KeyMapping("key.ynotfound.search",
            GLFW.GLFW_KEY_Y, "key.categories.inventory"));
        ScreenEvents.AFTER_INIT.register((client, screen, width, height) -> {
            if (!(screen instanceof AbstractContainerScreen<?>)) return;
            ScreenKeyboardEvents.allowKeyPress(screen).register((current, key, scan, modifiers) -> {
                if (!search.matches(key, scan) || current.getFocused() instanceof EditBox) return true;
                var slot = ((SlotAccessor) current).ynotfoundSlot();
                var connection = client.getConnection();
                if (slot == null || !slot.hasItem() || connection == null) return true;
                connection.sendCommand("ynotfound " + BuiltInRegistries.ITEM.getKey(slot.getItem().getItem()));
                return false;
            });
        });
    }
}
