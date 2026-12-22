package dev.ctux.ynotfound;

import com.mojang.brigadier.context.CommandContext;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.arguments.ResourceLocationArgument;
import net.minecraft.core.Registry;
import net.minecraft.server.level.*;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.entity.BlockEntity;

final class Storage {
    static void reply(ServerPlayer player, net.minecraft.network.chat.Component message) { player.displayClientMessage(message, false); }
    static net.minecraft.network.chat.MutableComponent literal(String text) { return new net.minecraft.network.chat.TextComponent(text); }
    static ResourceLocationArgument argument() { return ResourceLocationArgument.id(); }
    static Item resolve(CommandContext<CommandSourceStack> context) {
        return Registry.ITEM.get(ResourceLocationArgument.getId(context, "item"));
    }
    static ServerLevel level(ServerPlayer player) { return player.getLevel(); }
    static com.mojang.authlib.GameProfile owner(ServerPlayer player) {
        return player.getGameProfile();
    }
    static net.minecraft.nbt.CompoundTag metadata(BlockEntity box, ServerPlayer player) {
        return box.saveWithoutMetadata();
    }
}
