package dev.ctux.ynotfound;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.inventory.GuiContainer;
import net.minecraft.client.settings.KeyBinding;
import net.minecraft.inventory.Slot;
import net.minecraftforge.client.event.GuiScreenEvent;
import net.minecraftforge.fml.client.registry.ClientRegistry;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.relauncher.Side;
import org.lwjgl.input.Keyboard;

@Mod.EventBusSubscriber(modid = "ynotfound", value = Side.CLIENT)
public final class ForgeKeys {
    private static final KeyBinding SEARCH = new KeyBinding("key.ynotfound.search", Keyboard.KEY_Y, "key.categories.inventory");
    static { ClientRegistry.registerKeyBinding(SEARCH); }

    @SubscribeEvent public static void press(GuiScreenEvent.KeyboardInputEvent.Pre event) {
        if (!(event.getGui() instanceof GuiContainer) || !Keyboard.getEventKeyState()
                || Keyboard.isRepeatEvent() || Keyboard.getEventKey() != SEARCH.getKeyCode()) return;
        Slot slot = ((GuiContainer) event.getGui()).getSlotUnderMouse();
        if (slot == null || !slot.getHasStack()) return;
        Minecraft.getMinecraft().player.sendChatMessage("/ynotfound " + slot.getStack().getItem().getRegistryName());
        event.setCanceled(true);
    }
}
