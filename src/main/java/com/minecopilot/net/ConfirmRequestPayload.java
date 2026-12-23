package com.minecopilot.net;

import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/**
 * Servidor -> cliente: uma acao perigosa aguarda o "sim" do jogador.
 *
 * <p>O modelo fica bloqueado esperando a decisao real; enquanto o jogador nao
 * responde, nada e alterado no mundo.</p>
 */
public record ConfirmRequestPayload(String toolName, String description) implements CustomPacketPayload {
    public static final Type<ConfirmRequestPayload> TYPE = new Type<>(
            ResourceLocation.fromNamespaceAndPath("minecopilot", "confirm_request"));

    public static final StreamCodec<ByteBuf, ConfirmRequestPayload> CODEC = StreamCodec.composite(
            ByteBufCodecs.stringUtf8(64), ConfirmRequestPayload::toolName,
            ByteBufCodecs.stringUtf8(1024), ConfirmRequestPayload::description,
            ConfirmRequestPayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
