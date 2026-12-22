package com.minecopilot.tools;

import net.minecraft.server.level.ServerPlayer;

import java.util.UUID;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Contexto de execucao de uma ferramenta.
 *
 * <p>{@code cancelled} e compartilhado com o agente autonomo: o botao de
 * emergencia o marca e toda ferramenta longa deve verificar antes de cada passo.
 */
public final class ToolContext {
    private final ServerPlayer player;
    private final AtomicBoolean cancelled;
    private final AgentSession agentSession;

    public ToolContext(ServerPlayer player, AtomicBoolean cancelled, AgentSession agentSession) {
        this.player = player;
        this.cancelled = cancelled;
        this.agentSession = agentSession;
    }

    public ServerPlayer player() {
        return player;
    }

    public UUID playerId() {
        return player.getUUID();
    }

    public boolean isCancelled() {
        return cancelled.get();
    }

    public AgentSession agentSession() {
        return agentSession;
    }
}
