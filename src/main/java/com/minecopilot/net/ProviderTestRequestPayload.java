package com.minecopilot.net;

import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/** Cliente -> servidor: testar a conexao com o provedor ativo (botao Testar). */
public record ProviderTestRequestPayload(String providerId) implements CustomPacketPayload {
    public static final Type<ProviderTestRequestPayload> TYPE = new Type<>(
            ResourceLocation.fromNamespaceAndPath("minecopilot", "provider_test_request"));

    public static final StreamCodec<ByteBuf, ProviderTestRequestPayload> CODEC = StreamCodec.composite(
            ByteBufCodecs.stringUtf8(64), ProviderTestRequestPayload::providerId,
            ProviderTestRequestPayload::new);

    public ProviderTestRequestPayload {
        providerId = providerId == null ? "" : providerId;
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
