package com.minecopilot.tools;

import net.minecraft.server.level.ServerPlayer;

import java.util.UUID;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Contexto de execucao de uma ferramenta.
 *
 * <p>O cancelamento e compartilhado: a flag da pergunta atual e a sessao do
 * agente (quando existe) sao verificadas juntas. O botao de emergencia marca
 * ambas, e toda ferramenta longa deve consultar {@link #isCancelled()} antes
 * de cada passo.
 */
public final class ToolContext {
    private final String objective;
    public String objective() { return objective; }
    private final ServerPlayer player;
    private final AtomicBoolean cancelled;
    private final AgentSession agentSession;

    public ToolContext(ServerPlayer player, AtomicBoolean cancelled, AgentSession agentSession) {
        this(player, cancelled, agentSession, "");
    }

    public ToolContext(ServerPlayer player, AtomicBoolean cancelled, AgentSession agentSession, String objective) {
        this.objective = objective;
        this.player = player;
        this.cancelled = cancelled == null ? new AtomicBoolean() : cancelled;
        this.agentSession = agentSession;
    }

    public ServerPlayer player() {
        return player;
    }

    public UUID playerId() {
        return player.getUUID();
    }

    /** Flag compartilhada com quem iniciou a pergunta. */
    public AtomicBoolean cancelledFlag() {
        return cancelled;
    }

    public boolean isCancelled() {
        if (cancelled.get()) return true;
        AgentSession session = agentSession;
        return session != null && session.isCancelled();
    }

    public AgentSession agentSession() {
        return agentSession;
    }

    /** Mesmo contexto, agora vinculado a uma sessao do agente. */
    public ToolContext withAgentSession(AgentSession session) {
        return session == agentSession ? this : new ToolContext(player, cancelled, session, objective);
    }
}
