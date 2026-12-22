package dev.ctux.ynotfound;

import io.netty.channel.ChannelHandlerContext;
import io.netty.channel.ChannelOutboundHandlerAdapter;
import io.netty.channel.embedded.EmbeddedChannel;
import net.minecraft.network.Connection;
import net.minecraft.network.ConnectionProtocol;

public final class LoginReadTest {
    public static void main(String[] args) {
        var counter = new ChannelOutboundHandlerAdapter() {
            int reads;

            @Override public void read(ChannelHandlerContext context) {
                reads++;
                context.read();
            }
        };
        var channel = new EmbeddedChannel(counter);
        try {
            channel.attr(Connection.ATTRIBUTE_PROTOCOL).set(ConnectionProtocol.LOGIN);
            int before = counter.reads;
            LoginRead.resume(channel);
            if (counter.reads != before + 1) throw new AssertionError("No read during login");
            channel.config().setAutoRead(false);
            LoginRead.resume(channel);
            if (channel.config().isAutoRead() || counter.reads != before + 1)
                throw new AssertionError("Overrode a suspended channel");
            channel.config().setAutoRead(true);
            before = counter.reads;
            channel.attr(Connection.ATTRIBUTE_PROTOCOL).set(ConnectionProtocol.PLAY);
            LoginRead.resume(channel);
            channel.close();
            channel.attr(Connection.ATTRIBUTE_PROTOCOL).set(ConnectionProtocol.LOGIN);
            LoginRead.resume(channel);
            if (counter.reads != before) throw new AssertionError("Read outside active login");
        } finally {
            channel.finishAndReleaseAll();
        }
    }
}
