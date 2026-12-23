package com.minecopilot.net;

import com.minecopilot.MineCopilot;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;

/** Registro dos pacotes de rede do mod. */
public final class CopilotNetwork {
    public static final String PROTOCOL = "2";

    private CopilotNetwork() {}

    public static void register(RegisterPayloadHandlersEvent event) {
        PayloadRegistrar registrar = event.registrar(PROTOCOL).optional();
        registrar.playToServer(AskPayload.TYPE, AskPayload.CODEC, ServerPayloadHandlers::handleAsk);
        registrar.playToServer(EmergencyStopPayload.TYPE, EmergencyStopPayload.CODEC,
                ServerPayloadHandlers::handleStop);
        registrar.playToServer(ConfirmationReplyPayload.TYPE, ConfirmationReplyPayload.CODEC,
                ServerPayloadHandlers::handleConfirmation);
        registrar.playToServer(ClearHistoryPayload.TYPE, ClearHistoryPayload.CODEC,
                ServerPayloadHandlers::handleClearHistory);
        registrar.playToServer(HistoryRequestPayload.TYPE, HistoryRequestPayload.CODEC,
                ServerPayloadHandlers::handleHistoryRequest);
        registrar.playToServer(ProviderStatusRequestPayload.TYPE, ProviderStatusRequestPayload.CODEC,
                ServerPayloadHandlers::handleProviderStatusRequest);
        registrar.playToServer(ProviderConfigPayload.TYPE, ProviderConfigPayload.CODEC,
                ServerPayloadHandlers::handleProviderConfig);
        registrar.playToServer(ProviderTestRequestPayload.TYPE, ProviderTestRequestPayload.CODEC,
                ServerPayloadHandlers::handleProviderTest);
        // O handler do cliente referencia classes exclusivas do cliente; registra-lo
        // em um metodo separado garante que o servidor dedicado nunca as carregue.
        if (net.neoforged.fml.loading.FMLEnvironment.dist.isClient()) {
            ClientNetworkRegistration.register(registrar);
        }
        MineCopilot.LOGGER.debug("Pacotes do MineCopilot registrados");
    }
}
