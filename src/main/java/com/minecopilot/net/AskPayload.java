package com.minecopilot.net;

import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/** Mensagem do cliente para o servidor: uma pergunta ao assistente. */
public record AskPayload(String question) implements CustomPacketPayload {
    public static final Type<AskPayload> TYPE = new Type<>(
            ResourceLocation.fromNamespaceAndPath("minecopilot", "ask"));

    public static final StreamCodec<ByteBuf, AskPayload> CODEC = StreamCodec.composite(
            ByteBufCodecs.stringUtf8(8192), AskPayload::question,
            AskPayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
