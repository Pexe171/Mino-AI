package com.minecopilot.net;

import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/**
 * Servidor -> cliente: estado atual de um provedor para a tela de configuracao.
 *
 * <p>A chave vai mascarada (nunca o valor real): o cliente so precisa saber se
 * existe e um pedaco para o jogador reconhecer qual e.</p>
 */
public record ProviderStatusPayload(String providerId, String endpoint, String model,
                                    String maskedKey, boolean hasKey)
        implements CustomPacketPayload {
    public static final Type<ProviderStatusPayload> TYPE = new Type<>(
            ResourceLocation.fromNamespaceAndPath("minecopilot", "provider_status"));

    public static final StreamCodec<ByteBuf, ProviderStatusPayload> CODEC = StreamCodec.composite(
            ByteBufCodecs.stringUtf8(64), ProviderStatusPayload::providerId,
            ByteBufCodecs.stringUtf8(512), ProviderStatusPayload::endpoint,
            ByteBufCodecs.stringUtf8(256), ProviderStatusPayload::model,
            ByteBufCodecs.stringUtf8(32), ProviderStatusPayload::maskedKey,
            ByteBufCodecs.BOOL, ProviderStatusPayload::hasKey,
            ProviderStatusPayload::new);

    public ProviderStatusPayload {
        providerId = providerId == null ? "" : providerId;
        endpoint = endpoint == null ? "" : endpoint;
        model = model == null ? "" : model;
        maskedKey = maskedKey == null ? "" : maskedKey;
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
