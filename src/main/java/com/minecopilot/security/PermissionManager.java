package com.minecopilot.security;

import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Consumer;

/**
 * Concede, nega e registra o uso de ferramentas.
 *
 * <p>Chamado sempre na thread do servidor do jogo pelo executor. Acoes que
 * exigem confirmacao perguntam ao jogador (via callback) antes de rodar; o
 * resultado dessa conversa chega ao modelo pelo proprio resultado da
 * ferramenta, nunca por "achismo".</p>
 */
public final class PermissionManager {
    /** Resultado de uma tentativa de aprovacao. */
    public enum Approval {
        /** Executou imediatamente (nao exigia confirmacao). */
        RAN,
        /** Entregue ao jogador para confirmacao; roda depois (ou expira). */
        PENDING,
        /** Negado: sem permissao ou sem meio de confirmar. */
        DENIED
    }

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

    /** Aprovacao sem dono conhecido (mantida para chamadas antigas e testes). */
    public Approval requestApproval(String toolName, PermissionLevel declared, String description,
                                    Runnable onApproved) {
        return requestApproval(toolName, declared, description, null, onApproved, reason -> { });
    }

    /**
     * Verifica permissao e, se a acao exigir confirmacao, entrega ao handler.
     *
     * @param requester   quem pediu (usado para perguntar ao jogador certo)
     * @param onApproved  executa somente apos confirmacao (ou na hora, se nao exigir)
     * @param onDenied    recebe o motivo quando o jogador nega ou o tempo expira
     */
    public Approval requestApproval(String toolName, PermissionLevel declared, String description,
                                    Object requester, Runnable onApproved, Consumer<String> onDenied) {
        if (!isAllowed(toolName, declared)) return Approval.DENIED;
        PermissionLevel effective = limitFor(toolName, declared);
        if (!effective.requiresConfirmation()) {
            onApproved.run();
            return Approval.RAN;
        }
        Consumer<PendingAction> handler = confirmationHandler;
        if (handler == null) return Approval.DENIED;
        handler.accept(new PendingAction(toolName, effective, description, requester, onApproved, onDenied));
        return Approval.PENDING;
    }

    public record PendingAction(String toolName, PermissionLevel level, String description, Object requester,
                                Runnable onApproved, Consumer<String> onDenied) {
        public PendingAction(String toolName, PermissionLevel level, String description, Runnable onApproved) {
            this(toolName, level, description, null, onApproved, reason -> { });
        }
    }
}
