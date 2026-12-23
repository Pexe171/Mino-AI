package com.minecopilot.net;

import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/** Cliente -> servidor: pecar o historico salvo para exibir ao abrir a tela. */
public record HistoryRequestPayload() implements CustomPacketPayload {
    public static final Type<HistoryRequestPayload> TYPE = new Type<>(
            ResourceLocation.fromNamespaceAndPath("minecopilot", "history_request"));

    public static final StreamCodec<ByteBuf, HistoryRequestPayload> CODEC = StreamCodec.unit(
            new HistoryRequestPayload());

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
