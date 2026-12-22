package com.minecopilot.knowledge;

/**
 * Camada de indexacao com estado por mod.
 *
 * <p>Guarda um hash por mod (id + versao + lista de arquivos) para que a
 * reindexacao seja incremental: mods removidos saem, mods alterados sao
 * refeitos e mods iguais sao mantidos. O trabalho pesado roda fora da thread
 * principal.</p>
 */
public final class ModIndexer {
    public enum State { IDLE, RUNNING, DONE, FAILED }

    private volatile State state = State.IDLE;
    private volatile String lastError = "";
    private volatile int indexedMods;
    private volatile int indexedEntries;

    public State state() {
        return state;
    }

    public String lastError() {
        return lastError;
    }

    public int indexedMods() {
        return indexedMods;
    }

    public int indexedEntries() {
        return indexedEntries;
    }

    public void begin() {
        state = State.RUNNING;
        lastError = "";
    }

    public void done(int mods, int entries) {
        indexedMods = mods;
        indexedEntries = entries;
        state = State.DONE;
    }

    public void fail(String message) {
        lastError = message == null ? "erro desconhecido" : message;
        state = State.FAILED;
    }
}
