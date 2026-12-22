package dev.ctux.ynotfound;

import cpw.mods.fml.client.registry.ClientRegistry;
import cpw.mods.fml.common.FMLCommonHandler;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.common.gameevent.TickEvent;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.inventory.GuiContainer;
import net.minecraft.client.settings.KeyBinding;
import net.minecraft.item.Item;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.entity.player.ItemTooltipEvent;
import org.lwjgl.input.Keyboard;

public final class ForgeKeys {
    private final KeyBinding search = new KeyBinding("key.ynotfound.search", Keyboard.KEY_Y, "key.categories.inventory");
    private Item hovered;
    private boolean held;

    ForgeKeys() {
        ClientRegistry.registerKeyBinding(search);
        MinecraftForge.EVENT_BUS.register(this);
        FMLCommonHandler.instance().bus().register(this);
    }

    @SubscribeEvent public void tooltip(ItemTooltipEvent event) { hovered = event.itemStack.getItem(); }

    @SubscribeEvent public void frame(TickEvent.RenderTickEvent event) {
        if (event.phase == TickEvent.Phase.START) {
            hovered = null;
            return;
        }
        Minecraft client = Minecraft.getMinecraft();
        boolean pressed = search.getKeyCode() > 0 && Keyboard.isKeyDown(search.getKeyCode());
        if (pressed && !held && hovered != null && client.currentScreen instanceof GuiContainer && client.thePlayer != null)
            client.thePlayer.sendChatMessage("/ynotfound " + Item.itemRegistry.getNameForObject(hovered));
        held = pressed;
    }
}
