package com.minecopilot.net;

import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/** Cliente -> servidor: a tela abriu e quer o estado atual do provedor. */
public record ProviderStatusRequestPayload() implements CustomPacketPayload {
    public static final Type<ProviderStatusRequestPayload> TYPE = new Type<>(
            ResourceLocation.fromNamespaceAndPath("minecopilot", "provider_status_request"));

    public static final StreamCodec<ByteBuf, ProviderStatusRequestPayload> CODEC = StreamCodec.unit(
            new ProviderStatusRequestPayload());

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
