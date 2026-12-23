package com.minecopilot.autonomy;

import com.minecopilot.tools.AgentSession;

/**
 * Uma tarefa executavel pelo agente autonomo, avancada um passo por tick.
 *
 * <p>Implementacoes devem ser curtas por chamada (nunca dormir) e verificar
 * {@link #isCancelled()} antes de cada efeito no mundo.</p>
 */
public interface AgentTask {
    enum Status { RUNNING, DONE, FAILED }

    /** Nome curto para o log e a interface. */
    String name();

    /** Inicia a tarefa. */
    default void start() {
    }

    /**
     * Executa no maximo um passo.
     *
     * @return RUNNING enquanto houver trabalho, DONE/FAILED ao terminar
     */
    Status tick();

    /** Motivo legivel do resultado (sucesso, falha ou cancelamento). */
    String resultMessage();

    /** Cancelamento cooperativo: a tarefa deve parar no proximo passo. */
    default void cancel(String reason) {
    }

    /** Sessao do agente dona da tarefa (pode ser null para tarefas avulsas). */
    default AgentSession session() {
        return null;
    }

    default boolean isCancelled() {
        AgentSession session = session();
        return session != null && session.isCancelled();
    }

    /** Numero maximo de ticks antes de a tarefa ser abortada por seguranca. */
    default int timeoutTicks() {
        return 20 * 60;
    }
}
