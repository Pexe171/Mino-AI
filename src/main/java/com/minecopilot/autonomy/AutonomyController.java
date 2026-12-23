package com.minecopilot.autonomy;

import com.minecopilot.MineCopilot;
import com.minecopilot.tools.AgentSession;
import net.minecraft.server.MinecraftServer;

import java.util.ArrayDeque;
import java.util.Deque;

/**
 * Fila de tarefas do agente autonomo, avancada uma por tick no servidor.
 *
 * <p>Garantias de seguranca:</p>
 * <ul>
 *   <li>uma tarefa por vez, com timeout proprio;</li>
 *   <li>{@link #stop(String)} cancela a tarefa atual e limpa a fila;</li>
 *   <li>nunca bloqueia: cada tick executa no maximo um passo curto;</li>
 *   <li>falha de uma tarefa nao derruba o servidor nem o agente.</li>
 * </ul>
 */
public final class AutonomyController {
    private final Deque<AgentTask> queue = new ArrayDeque<>();
    private AgentTask current;
    private AgentSession session;
    private int ticks;
    private String lastMessage = "";

    /** Enfileira uma tarefa (executada quando a atual terminar). */
    public synchronized void submit(AgentTask task) {
        queue.add(task);
    }

    /** Define a sessao do agente para as proximas tarefas. */
    public synchronized void attach(AgentSession newSession) {
        this.session = newSession;
        if (newSession == null) {
            stop("Sessao encerrada");
        }
    }

    /** Solta a sessao atual sem cancela-la (usado quando o agente termina normalmente). */
    public synchronized void detach() {
        this.session = null;
    }

    public synchronized AgentSession session() {
        return session;
    }

    public synchronized boolean isBusy() {
        return current != null || !queue.isEmpty();
    }

    public synchronized String lastMessage() {
        return lastMessage;
    }

    public synchronized String currentTaskName() {
        return current == null ? "" : current.name();
    }

    /** Para tudo: cancela a tarefa atual, esvazia a fila e encerra a sessao. */
    public synchronized void stop(String reason) {
        if (current != null) {
            current.cancel(reason);
            current = null;
        }
        for (var pending : queue) pending.cancel(reason);
        queue.clear();
        if (session != null) {
            session.cancel(reason);
            session = null;
        }
        lastMessage = reason == null ? "" : reason;
        ticks = 0;
    }

    /** Chamado na thread do servidor a cada tick. */
    public synchronized void tick(MinecraftServer server) {
        if (current == null) {
            current = queue.poll();
            if (current == null) return;
            ticks = 0;
            try {
                current.start();
            } catch (RuntimeException e) {
                MineCopilot.LOGGER.warn("Tarefa {} falhou ao iniciar", current.name(), e);
                lastMessage = "Falha ao iniciar " + current.name();
                current = null;
                return;
            }
        }

        ticks++;
        AgentTask.Status status;
        try {
            status = current.tick();
        } catch (RuntimeException e) {
            MineCopilot.LOGGER.warn("Tarefa {} falhou", current.name(), e);
            status = AgentTask.Status.FAILED;
            lastMessage = "Falha: " + e.getMessage();
        }
        if (status != AgentTask.Status.RUNNING) {
            lastMessage = current.resultMessage();
            current = null;
            ticks = 0;
            return;
        }
        if (ticks > current.timeoutTicks()) {
            current.cancel("Tempo esgotado");
            lastMessage = "Tarefa " + current.name() + " cancelada por timeout";
            current = null;
            ticks = 0;
        }
    }
}
