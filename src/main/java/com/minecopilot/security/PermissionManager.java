package com.minecopilot.security;

import java.util.EnumSet;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Consumer;

/**
 * Concede, nega e registra o uso de ferramentas.
 *
 * <p>Chamado sempre na thread do servidor do jogo pelo executor. Acoes que
 * exigem confirmacao perguntam ao jogador (via callback) antes de rodar.</p>
 */
public final class PermissionManager {
    private final ConcurrentHashMap<String, PermissionLevel> overrides = new ConcurrentHashMap<>();
    private final PermissionLevel globalLimit;
    private volatile Consumer<PendingAction> confirmationHandler;

    public PermissionManager(PermissionLevel globalLimit) {
        this.globalLimit = globalLimit;
    }

    public void setConfirmationHandler(Consumer<PendingAction> handler) {
        this.confirmationHandler = handler;
    }

    public PermissionLevel limitFor(String toolName, PermissionLevel declared) {
        PermissionLevel override = overrides.get(toolName);
        return override == null ? declared : override;
    }

    /** Limite global de permissao do jogador. */
    public PermissionLevel limit() {
        return globalLimit;
    }

    public boolean isAllowed(String toolName, PermissionLevel declared) {
        PermissionLevel effective = limitFor(toolName, declared);
        return effective.atMost(globalLimit);
    }

    public void override(String toolName, PermissionLevel level) {
        overrides.put(toolName, level);
    }

    public void clearOverride(String toolName) {
        overrides.remove(toolName);
    }

    /**
     * Verifica permissao e, se a acao exigir confirmacao, entrega ao handler e
     * devolve {@code false} ate o jogador confirmar.
     */
    public boolean requestApproval(String toolName, PermissionLevel declared, String description,
                                   Runnable onApproved) {
        if (!isAllowed(toolName, declared)) return false;
        PermissionLevel effective = limitFor(toolName, declared);
        if (!effective.requiresConfirmation()) {
            onApproved.run();
            return true;
        }
        Consumer<PendingAction> handler = confirmationHandler;
        if (handler == null) return false;
        handler.accept(new PendingAction(toolName, effective, description, onApproved));
        return false;
    }

    public record PendingAction(String toolName, PermissionLevel level, String description, Runnable onApproved) {}
}
