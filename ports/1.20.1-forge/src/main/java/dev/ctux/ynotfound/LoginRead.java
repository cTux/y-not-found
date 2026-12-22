package dev.ctux.ynotfound;

import io.netty.channel.Channel;
import java.util.concurrent.TimeUnit;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.ConnectScreen;
import net.minecraft.network.Connection;
import net.minecraft.network.ConnectionProtocol;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid = "ynotfound", value = Dist.CLIENT)
public final class LoginRead {
    private static Connection pending;

    @SubscribeEvent
    public static void tick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        if (!(Minecraft.getInstance().screen instanceof ConnectScreen screen)) {
            pending = null;
            return;
        }
        Connection connection = screen.connection;
        if (connection == null || connection == pending || !connection.isConnected()) return;
        Channel channel = connection.channel();
        if (channel.attr(Connection.ATTRIBUTE_PROTOCOL).get() != ConnectionProtocol.LOGIN) return;
        pending = connection;
        channel.eventLoop().schedule(() -> resume(channel), 1, TimeUnit.SECONDS);
    }

    // During the handshake Netty can lose OP_READ while auto-read remains true.
    // Re-arm it once on the event loop, respecting a deliberate pause or protocol change.
    static void resume(Channel channel) {
        if (channel.isActive() && channel.config().isAutoRead()
                && channel.attr(Connection.ATTRIBUTE_PROTOCOL).get() == ConnectionProtocol.LOGIN) {
            channel.read();
        }
    }
}
