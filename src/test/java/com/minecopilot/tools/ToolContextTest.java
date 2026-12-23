package com.minecopilot.tools;

import org.junit.jupiter.api.Test;

import java.util.UUID;
import java.util.concurrent.atomic.AtomicBoolean;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Cancelamento compartilhado entre a pergunta atual e a sessao do agente.
 *
 * <p>O jogador nao e usado por {@code isCancelled}, entao {@code null} serve
 * para isolar a logica da parte de Minecraft.</p>
 */
class ToolContextTest {

    @Test
    void questionFlagCancels() {
        AtomicBoolean flag = new AtomicBoolean();
        ToolContext context = new ToolContext(null, flag, null);
        assertFalse(context.isCancelled());
        flag.set(true);
        assertTrue(context.isCancelled());
    }

    @Test
    void agentSessionCancellationAlsoCancels() {
        AgentSession session = new AgentSession(UUID.randomUUID(), "minerar");
        ToolContext context = new ToolContext(null, new AtomicBoolean(), session);
        assertFalse(context.isCancelled());

        session.cancel("Interrompido pelo jogador");
        assertTrue(context.isCancelled());
    }

    @Test
    void withAgentSessionKeepsTheSameFlag() {
        AtomicBoolean flag = new AtomicBoolean();
        AgentSession session = new AgentSession(UUID.randomUUID(), "coletar");
        ToolContext linked = new ToolContext(null, flag, null).withAgentSession(session);

        assertTrue(linked.cancelledFlag() == flag);
        assertTrue(linked.agentSession() == session);
        flag.set(true);
        assertTrue(linked.isCancelled());
    }

    @Test
    void nullFlagIsTolerated() {
        ToolContext context = new ToolContext(null, null, null);
        assertFalse(context.isCancelled());
        context.cancelledFlag().set(true);
        assertTrue(context.isCancelled());
    }
}
