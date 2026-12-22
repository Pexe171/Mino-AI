package com.minecopilot.net;

import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/** Mensagem do cliente para o servidor: parar imediatamente o agente. */
public record EmergencyStopPayload() implements CustomPacketPayload {
    public static final Type<EmergencyStopPayload> TYPE = new Type<>(
            ResourceLocation.fromNamespaceAndPath("minecopilot", "stop"));

    public static final StreamCodec<ByteBuf, EmergencyStopPayload> CODEC = StreamCodec.unit(
            new EmergencyStopPayload());

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
