package com.minecopilot.net;

import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/**
 * Cliente -> servidor: chave, endpoint e modelo digitados na tela do jogo.
 *
 * <p>A chave viaja apenas dentro da conexao ja autenticada do jogo (nunca por
 * log ou chat) e e gravada pelo servidor no cofre local. Campos vazios
 * significam "manter o valor atual".</p>
 */
public record ProviderConfigPayload(String providerId, String apiKey, String endpoint, String model)
        implements CustomPacketPayload {
    public static final Type<ProviderConfigPayload> TYPE = new Type<>(
            ResourceLocation.fromNamespaceAndPath("minecopilot", "provider_config"));

    public static final StreamCodec<ByteBuf, ProviderConfigPayload> CODEC = StreamCodec.composite(
            ByteBufCodecs.stringUtf8(64), ProviderConfigPayload::providerId,
            ByteBufCodecs.stringUtf8(4096), ProviderConfigPayload::apiKey,
            ByteBufCodecs.stringUtf8(512), ProviderConfigPayload::endpoint,
            ByteBufCodecs.stringUtf8(256), ProviderConfigPayload::model,
            ProviderConfigPayload::new);

    public ProviderConfigPayload {
        providerId = providerId == null ? "" : providerId;
        apiKey = apiKey == null ? "" : apiKey;
        endpoint = endpoint == null ? "" : endpoint;
        model = model == null ? "" : model;
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
