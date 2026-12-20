package dev.ctux.ynotfound;

import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

record SearchRequest(ResourceLocation id, boolean fluid) implements CustomPacketPayload {
    static final Type<SearchRequest> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath("ynotfound", "search"));
    static final StreamCodec<ByteBuf, SearchRequest> CODEC = StreamCodec.composite(
        ResourceLocation.STREAM_CODEC, SearchRequest::id,
        ByteBufCodecs.BOOL, SearchRequest::fluid, SearchRequest::new);

    @Override
    public Type<SearchRequest> type() {
        return TYPE;
    }
}
