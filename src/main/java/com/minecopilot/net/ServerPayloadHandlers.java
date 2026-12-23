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
 * Pacotes que tocam o mundo (agente, confirmacao, parada) entram direto no
 * enfileiramento do servidor para rodar na thread correta.</p>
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
                        // Consumo e provedor ativo: o cliente so exibe, nunca calcula custo.
                        var snapshot = service.usage().snapshot();
                        String metrics = String.format(java.util.Locale.ROOT,
                                "%s | %d req | %d tokens | US$ %.4f",
                                service.provider().displayName(), snapshot.requests(),
                                snapshot.inputTokens() + snapshot.outputTokens(), snapshot.costUsd());
                        context.reply(AssistantReplyPayload.response(outcome.text(), actions, metrics));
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
            boolean stopped = service != null && service.emergencyStop(player);
            context.reply(AssistantReplyPayload.response(stopped
                    ? "Agente interrompido."
                    : "Nenhum agente em execucao.", "", ""));
        });
    }

    public static void handleConfirmation(ConfirmationReplyPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (!(context.player() instanceof ServerPlayer player)) return;
            AssistantService service = ServerLifecycle.get(player.getServer());
            if (service != null) service.resolveConfirmation(player, payload.approved());
        });
    }

    public static void handleClearHistory(ClearHistoryPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (!(context.player() instanceof ServerPlayer player)) return;
            AssistantService service = ServerLifecycle.get(player.getServer());
            if (service == null) return;
            service.clearHistory(player).thenRun(() ->
                    player.getServer().execute(() -> context.reply(
                            AssistantReplyPayload.progress("Historico da conversa apagado."))));
        });
    }

    public static void handleHistoryRequest(HistoryRequestPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (!(context.player() instanceof ServerPlayer player)) return;
            AssistantService service = ServerLifecycle.get(player.getServer());
            if (service == null) return;
            service.history(player).thenAccept(entries ->
                    player.getServer().execute(() -> context.reply(
                            HistoryPayload.of(entries))));
        });
    }

    // --- Configuracao do provedor pela tela do jogo -----------------------

    /**
     * Quem pode alterar credenciais.
     *
     * <p>No singleplayer (ou LAN do dono do mundo) e o proprio jogador; em
     * servidor dedicado apenas operadores. Sem isso qualquer jogador poderia
     * trocar a chave usada pelo servidor.</p>
     */
    private static boolean mayConfigure(ServerPlayer player) {
        if (player.hasPermissions(2)) return true;
        return player.getServer() != null
                && player.getServer().isSingleplayerOwner(player.getGameProfile());
    }

    public static void handleProviderStatusRequest(ProviderStatusRequestPayload payload,
                                                   IPayloadContext context) {
        context.enqueueWork(() -> {
            if (!(context.player() instanceof ServerPlayer player)) return;
            AssistantService service = ServerLifecycle.get(player.getServer());
            if (service == null) return;
            String providerId = service.defaultProviderId();
            context.reply(new ProviderStatusPayload(providerId,
                    com.minecopilot.config.AiConfig.endpointFor(providerId),
                    com.minecopilot.config.AiConfig.modelFor(providerId),
                    service.maskedSecret(providerId),
                    !service.maskedSecret(providerId).isEmpty()));
        });
    }

    public static void handleProviderConfig(ProviderConfigPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (!(context.player() instanceof ServerPlayer player)) return;
            if (!mayConfigure(player)) {
                context.reply(AssistantReplyPayload.error(
                        "Apenas operadores podem alterar a chave do MineCopilot neste servidor."));
                return;
            }
            AssistantService service = ServerLifecycle.get(player.getServer());
            if (service == null) return;
            // Gravar chave e TOML e IO de disco: sai da thread do servidor.
            java.util.concurrent.CompletableFuture
                    .supplyAsync(() -> service.applyProviderSettings(payload.providerId(),
                            payload.apiKey(), payload.endpoint(), payload.model()),
                            com.minecopilot.provider.openai.ProviderExecutors.io())
                    .thenAccept(message -> player.getServer().execute(() -> {
                        context.reply(AssistantReplyPayload.progress(message));
                        context.reply(new ProviderStatusPayload(service.defaultProviderId(),
                                com.minecopilot.config.AiConfig.endpointFor(service.defaultProviderId()),
                                com.minecopilot.config.AiConfig.modelFor(service.defaultProviderId()),
                                service.maskedSecret(service.defaultProviderId()),
                                !service.maskedSecret(service.defaultProviderId()).isEmpty()));
                    }));
        });
    }

    public static void handleProviderTest(ProviderTestRequestPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (!(context.player() instanceof ServerPlayer player)) return;
            AssistantService service = ServerLifecycle.get(player.getServer());
            if (service == null) return;
            String providerId = payload.providerId().isBlank()
                    ? service.defaultProviderId() : payload.providerId();
            service.testProvider(providerId).thenAccept(health ->
                    player.getServer().execute(() -> context.reply(
                            AssistantReplyPayload.progress((health.ok() ? "Teste OK: " : "Teste falhou: ")
                                    + health.message()))));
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
