package com.minecopilot.net;

import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/** Cliente -> servidor: apagar o historico salvo desta conversa. */
public record ClearHistoryPayload() implements CustomPacketPayload {
    public static final Type<ClearHistoryPayload> TYPE = new Type<>(
            ResourceLocation.fromNamespaceAndPath("minecopilot", "clear_history"));

    public static final StreamCodec<ByteBuf, ClearHistoryPayload> CODEC = StreamCodec.unit(
            new ClearHistoryPayload());

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
