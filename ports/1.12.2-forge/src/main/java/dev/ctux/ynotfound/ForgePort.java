package dev.ctux.ynotfound;

import net.minecraft.command.*;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.item.*;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.text.TextComponentString;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.event.*;

@Mod(modid = "ynotfound", name = "Y Not Found", version = ForgePort.VERSION, acceptedMinecraftVersions = "[1.12.2]")
public final class ForgePort {
    static final String VERSION = BuildVersion.VERSION;
    private InventorySearch search;

    @Mod.EventHandler public void init(FMLPreInitializationEvent event) {
        search = new InventorySearch(new PortConfig(event.getModConfigurationDirectory().toPath(), Target.ID, Target.readers()));
    }

    @Mod.EventHandler public void register(FMLServerStartingEvent event) {
        event.registerServerCommand(new CommandBase() {
            public String getName() { return "ynotfound"; }
            public String getUsage(ICommandSender sender) { return "/ynotfound <item>"; }
            @Override public boolean checkPermission(MinecraftServer server, ICommandSender sender) {
                return sender instanceof EntityPlayerMP;
            }
            public void execute(MinecraftServer server, ICommandSender sender, String[] args) throws CommandException {
                if (args.length != 1) throw new WrongUsageException(getUsage(sender));
                EntityPlayerMP player = getCommandSenderAsPlayer(sender);
                Item item = getItemByText(sender, args[0]);
                String result = search.find(player.getUniqueID(), item.getRegistryName().toString(),
                    i -> count(player.inventory.getStackInSlot(i), item),
                    i -> count(player.getInventoryEnderChest().getStackInSlot(i), item));
                player.sendMessage(new TextComponentString(result));
            }
        });
    }

    private static int count(ItemStack stack, Item item) {
        return !stack.isEmpty() && stack.getItem() == item ? stack.getCount() : 0;
    }
}
