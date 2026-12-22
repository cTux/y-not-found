package dev.ctux.ynotfound;

import cpw.mods.fml.common.Mod;
import cpw.mods.fml.common.event.*;
import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import net.minecraft.command.*;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.item.*;
import net.minecraft.util.ChatComponentText;

@Mod(modid = "ynotfound", name = "Y Not Found", version = BuildVersion.VERSION, acceptedMinecraftVersions = "[1.7.10]")
public final class ForgePort {
    private InventorySearch search;

    @Mod.EventHandler public void init(FMLPreInitializationEvent event) {
        search = new InventorySearch(new PortConfig(event.getModConfigurationDirectory().toPath(), Target.ID, Target.readers()));
    }

    @SideOnly(Side.CLIENT)
    @Mod.EventHandler public void client(FMLInitializationEvent event) { new ForgeKeys(); }

    @Mod.EventHandler public void register(FMLServerStartingEvent event) {
        event.registerServerCommand(new CommandBase() {
            public String getCommandName() { return "ynotfound"; }
            public String getCommandUsage(ICommandSender sender) { return "/ynotfound <item>"; }
            @Override public boolean canCommandSenderUseCommand(ICommandSender sender) {
                return sender instanceof EntityPlayerMP;
            }
            public void processCommand(ICommandSender sender, String[] args) {
                if (args.length != 1) throw new WrongUsageException(getCommandUsage(sender));
                EntityPlayerMP player = getCommandSenderAsPlayer(sender);
                Item item = getItemByText(sender, args[0]);
                String result = search.find(player.getUniqueID(), Item.itemRegistry.getNameForObject(item),
                    i -> count(player.inventory.getStackInSlot(i), item),
                    i -> count(player.getInventoryEnderChest().getStackInSlot(i), item));
                player.addChatMessage(new ChatComponentText(result));
            }
        });
    }

    private static int count(ItemStack stack, Item item) {
        return stack != null && stack.getItem() == item ? stack.stackSize : 0;
    }
}
