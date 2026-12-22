package dev.ctux.ynotfound;

import com.mojang.brigadier.context.CommandContext;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.arguments.IdentifierArgument;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.*;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.entity.BlockEntity;

final class Storage {
    static void reply(ServerPlayer player, net.minecraft.network.chat.Component message) { player.sendSystemMessage(message); }
    static net.minecraft.network.chat.MutableComponent literal(String text) { return net.minecraft.network.chat.Component.literal(text); }
    static com.mojang.brigadier.arguments.ArgumentType<net.minecraft.resources.Identifier> argument() { return IdentifierArgument.id(); }
    static Item resolve(CommandContext<CommandSourceStack> context) {
        return BuiltInRegistries.ITEM.getValue(IdentifierArgument.getId(context, "item"));
    }
    static ServerLevel level(ServerPlayer player) { return player.level(); }
    static net.minecraft.server.players.NameAndId owner(ServerPlayer player) {
        return player.nameAndId();
    }
    static net.minecraft.nbt.CompoundTag metadata(BlockEntity box, ServerPlayer player) {
        return box.saveWithoutMetadata(player.registryAccess());
    }
}
