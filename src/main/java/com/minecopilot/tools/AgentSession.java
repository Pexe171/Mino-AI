package com.minecopilot.tools;

import java.time.Instant;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;

/**
 * Estado de um agente autonomo em execucao.
 *
 * <p>O {@code cancelled} e o mesmo objeto compartilhado com as ferramentas; o
 * botao de emergencia chama {@link #cancel(String)} e a navegacao/machines de
 * estado verificam a flag a cada passo.
 */
public final class AgentSession {
    public enum State { IDLE, PLANNING, RUNNING, PAUSED, CANCELLED, FINISHED, FAILED }

    private final UUID id = UUID.randomUUID();
    private final UUID playerId;
    private final String goal;
    private final AtomicBoolean cancelled = new AtomicBoolean();
    private final AtomicReference<State> state = new AtomicReference<>(State.PLANNING);
    private final Instant startedAt = Instant.now();
    private volatile String lastStep = "";
    private volatile String cancelReason = "";

    public AgentSession(UUID playerId, String goal) {
        this.playerId = playerId;
        this.goal = goal;
    }

    public UUID id() { return id; }
    public UUID playerId() { return playerId; }
    public String goal() { return goal; }
    public AtomicBoolean cancelledFlag() { return cancelled; }
    public boolean isCancelled() { return cancelled.get(); }
    public State state() { return state.get(); }
    public void setState(State newState) { state.set(newState); }
    public Instant startedAt() { return startedAt; }
    public String lastStep() { return lastStep; }
    public void setLastStep(String step) { this.lastStep = step; }
    public String cancelReason() { return cancelReason; }

    public void cancel(String reason) {
        cancelReason = reason == null ? "" : reason;
        cancelled.set(true);
        state.set(State.CANCELLED);
    }
}
