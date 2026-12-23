package com.minecopilot.net;

import net.neoforged.neoforge.network.registration.PayloadRegistrar;

/**
 * Registro dos pacotes servidor->cliente.
 *
 * <p>Classe carregada apenas no cliente; referencia o handler que usa
 * {@code net.minecraft.client} sem quebrar o servidor dedicado.</p>
 */
final class ClientNetworkRegistration {
    private ClientNetworkRegistration() {
    }

    static void register(PayloadRegistrar registrar) {
        registrar.playToClient(AssistantReplyPayload.TYPE, AssistantReplyPayload.CODEC,
                com.minecopilot.client.ClientPayloadHandlers::handleReply);
        registrar.playToClient(ConfirmRequestPayload.TYPE, ConfirmRequestPayload.CODEC,
                com.minecopilot.client.ClientPayloadHandlers::handleConfirmRequest);
        registrar.playToClient(HistoryPayload.TYPE, HistoryPayload.CODEC,
                com.minecopilot.client.ClientPayloadHandlers::handleHistory);
        registrar.playToClient(ProviderStatusPayload.TYPE, ProviderStatusPayload.CODEC,
                com.minecopilot.client.ClientPayloadHandlers::handleProviderStatus);
    }
}
