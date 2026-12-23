package com.minecopilot.net;

import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/** Cliente -> servidor: resposta do jogador a uma confirmacao pendente. */
public record ConfirmationReplyPayload(boolean approved) implements CustomPacketPayload {
    public static final Type<ConfirmationReplyPayload> TYPE = new Type<>(
            ResourceLocation.fromNamespaceAndPath("minecopilot", "confirm_reply"));

    public static final StreamCodec<ByteBuf, ConfirmationReplyPayload> CODEC = StreamCodec.composite(
            ByteBufCodecs.BOOL, ConfirmationReplyPayload::approved,
            ConfirmationReplyPayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
