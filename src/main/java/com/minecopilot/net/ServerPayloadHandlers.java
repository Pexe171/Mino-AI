package com.minecopilot.net;

import com.minecopilot.MineCopilot;
import com.minecopilot.ServerLifecycle;
import com.minecopilot.ai.AssistantEngine;
import com.minecopilot.assistant.AssistantService;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * Tratamento dos pacotes no servidor.
 *
 * <p>Toda a logica roda fora do tick (executor de IO) e retorna por
 * {@code server.execute} apenas para enviar a resposta ou ler estado do jogo.
 */
public final class ServerPayloadHandlers {
    private ServerPayloadHandlers() {}

    public static void handleAsk(AskPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (!(context.player() instanceof ServerPlayer player)) return;
            AssistantService service = ServerLifecycle.get(player.getServer());
            if (service == null) {
                context.reply(AssistantReplyPayload.error("Assistente ainda inicializando. Tente novamente."));
                return;
            }
            String question = payload.question() == null ? "" : payload.question().trim();
            if (question.isEmpty()) return;
            if (question.length() > 4000) question = question.substring(0, 4000);

            final String finalQuestion = question;
            service.ask(player, finalQuestion,
                    progress -> context.reply(AssistantReplyPayload.progress(progress)),
                    outcome -> {
                        String actions = String.join("\n", outcome.toolLog());
                        context.reply(AssistantReplyPayload.response(outcome.text(), actions));
                    }).exceptionally(error -> {
                Throwable cause = error.getCause() == null ? error : error.getCause();
                String friendly = AssistantEngine.friendlyError(cause);
                player.getServer().execute(() -> context.reply(AssistantReplyPayload.error(friendly)));
                MineCopilot.LOGGER.debug("Pergunta falhou: {}", friendly);
                return null;
            });
        });
    }

    public static void handleStop(EmergencyStopPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (!(context.player() instanceof ServerPlayer player)) return;
            AssistantService service = ServerLifecycle.get(player.getServer());
            boolean stopped = service != null && service.emergencyStop();
            context.reply(AssistantReplyPayload.progress(stopped
                    ? "Agente interrompido."
                    : "Nenhum agente em execucao."));
        });
    }

    /** Garante que o cliente receba uma mensagem legivel mesmo em erro interno. */
    public static void safeReply(IPayloadContext context, String message) {
        try {
            context.reply(AssistantReplyPayload.error(message));
        } catch (RuntimeException e) {
            // conexao fechada: nada a fazer
        }
    }

    public static Component literal(String text) {
        return Component.literal(text);
    }
}
