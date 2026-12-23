package com.minecopilot.net;

import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/**
 * Mensagem do servidor para o cliente: progresso, resposta final ou erro.
 *
 * @param kind    progress, response ou error
 * @param text    conteudo
 * @param actions acoes de ferramenta executadas (uma por linha)
 * @param metrics consumo resumido (requisicoes, tokens, custo) ou vazio
 */
public record AssistantReplyPayload(String kind, String text, String actions, String metrics)
        implements CustomPacketPayload {
    public static final Type<AssistantReplyPayload> TYPE = new Type<>(
            ResourceLocation.fromNamespaceAndPath("minecopilot", "reply"));

    public static final StreamCodec<ByteBuf, AssistantReplyPayload> CODEC = StreamCodec.composite(
            ByteBufCodecs.stringUtf8(32), AssistantReplyPayload::kind,
            ByteBufCodecs.stringUtf8(65536), AssistantReplyPayload::text,
            ByteBufCodecs.stringUtf8(16384), AssistantReplyPayload::actions,
            ByteBufCodecs.stringUtf8(256), AssistantReplyPayload::metrics,
            AssistantReplyPayload::new);

    public AssistantReplyPayload(String kind, String text, String actions) {
        this(kind, text, actions, "");
    }

    public static AssistantReplyPayload progress(String text) {
        return new AssistantReplyPayload("progress", text, "", "");
    }

    public static AssistantReplyPayload response(String text, String actions) {
        return new AssistantReplyPayload("response", text, actions, "");
    }

    public static AssistantReplyPayload response(String text, String actions, String metrics) {
        return new AssistantReplyPayload("response", text, actions, metrics);
    }

    public static AssistantReplyPayload error(String text) {
        return new AssistantReplyPayload("error", text, "", "");
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
