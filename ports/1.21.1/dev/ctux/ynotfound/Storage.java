package dev.ctux.ynotfound;

import com.mojang.brigadier.context.CommandContext;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.arguments.ResourceLocationArgument;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.*;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.entity.BlockEntity;

final class Storage {
    static void reply(ServerPlayer player, net.minecraft.network.chat.Component message) { player.sendSystemMessage(message); }
    static net.minecraft.network.chat.MutableComponent literal(String text) { return net.minecraft.network.chat.Component.literal(text); }
    static ResourceLocationArgument argument() { return ResourceLocationArgument.id(); }
    static Item resolve(CommandContext<CommandSourceStack> context) {
        return BuiltInRegistries.ITEM.get(ResourceLocationArgument.getId(context, "item"));
    }
    static ServerLevel level(ServerPlayer player) { return player.serverLevel(); }
    static com.mojang.authlib.GameProfile owner(ServerPlayer player) {
        return player.getGameProfile();
    }
    static net.minecraft.nbt.CompoundTag metadata(BlockEntity box, ServerPlayer player) {
        return box.saveWithoutMetadata(player.registryAccess());
    }
}
