package dev.ctux.ynotfound;

import net.minecraft.command.Commands;
import net.minecraft.command.arguments.ResourceLocationArgument;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.util.text.StringTextComponent;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.loading.FMLPaths;
import net.minecraftforge.registries.ForgeRegistries;

@Mod("ynotfound")
public final class ForgePort {
    public ForgePort() {
        MinecraftForge.EVENT_BUS.addListener(this::register);
    }

    private void register(RegisterCommandsEvent event) {
        InventorySearch search = new InventorySearch(new PortConfig(FMLPaths.CONFIGDIR.get(), Target.ID, Target.readers()));
        event.getDispatcher().register(Commands.literal("ynotfound")
            .then(Commands.argument("item", ResourceLocationArgument.resourceLocation()).executes(context -> {
                net.minecraft.entity.player.ServerPlayerEntity player = context.getSource().asPlayer();
                net.minecraft.util.ResourceLocation id = ResourceLocationArgument.getResourceLocation(context, "item");
                Item item = ForgeRegistries.ITEMS.getValue(id);
                if (item == null) return 0;
                String result = search.find(player.getUniqueID(), id.toString(),
                    i -> count(player.inventory.getStackInSlot(i), item),
                    i -> count(player.getInventoryEnderChest().getStackInSlot(i), item));
                player.sendStatusMessage(new StringTextComponent(result), false);
                return 1;
            })));
    }

    private static int count(ItemStack stack, Item item) {
        return !stack.isEmpty() && stack.getItem() == item ? stack.getCount() : 0;
    }
}
