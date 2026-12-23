package com.minecopilot.assistant;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Consumer;

/**
 * Acoes perigosas esperando o "sim" ou "nao" do jogador.
 *
 * <p>Uma confirmacao por jogador por vez: o modelo recebe a resposta real da
 * decisao (ou uma negativa por expiracao), nunca uma suposicao. Logica pura,
 * sem Minecraft, para poder ser testada.</p>
 */
public final class PendingApprovals {

    public record Pending(String toolName, String description, long requestedAt,
                          Runnable onApprove, Consumer<String> onDeny) {}

    public enum Resolution { APPROVED, DENIED, EXPIRED, NONE }

    private final Map<UUID, Pending> byPlayer = new ConcurrentHashMap<>();

    /**
     * Enfileira; recusa se o jogador ja tem uma confirmacao aberta.
     *
     * @return true se aceito; false se ja havia outra esperando (a nova e negada
     *         pelo chamador, que informa o modelo)
     */
    public boolean offer(UUID playerId, Pending pending) {
        return byPlayer.putIfAbsent(playerId, pending) == null;
    }

    /** Resolve a confirmacao aberta do jogador (se houver e dentro do prazo). */
    public Resolution resolve(UUID playerId, boolean approved, long now, long ttlMillis) {
        Pending pending = byPlayer.remove(playerId);
        if (pending == null) return Resolution.NONE;
        if (now - pending.requestedAt() > ttlMillis) {
            pending.onDeny().accept("Confirmacao expirada; acao cancelada");
            return Resolution.EXPIRED;
        }
        if (approved) {
            pending.onApprove().run();
            return Resolution.APPROVED;
        }
        pending.onDeny().accept("O jogador negou a acao");
        return Resolution.DENIED;
    }

    /** Nega tudo (parada de emergencia, jogador saiu, servidor parou). */
    public int denyAll(String reason) {
        List<Pending> all = new ArrayList<>(byPlayer.values());
        byPlayer.clear();
        for (Pending pending : all) pending.onDeny().accept(reason);
        return all.size();
    }

    /** Nega confirmacoes vencidas (chamado no tick do servidor). */
    public int sweep(long now, long ttlMillis) {
        List<UUID> expired = new ArrayList<>();
        byPlayer.forEach((playerId, pending) -> {
            if (now - pending.requestedAt() > ttlMillis) expired.add(playerId);
        });
        int count = 0;
        for (UUID playerId : expired) {
            if (resolve(playerId, false, now, ttlMillis) == Resolution.EXPIRED) count++;
        }
        return count;
    }

    public boolean hasPending(UUID playerId) {
        return byPlayer.containsKey(playerId);
    }

    public int size() {
        return byPlayer.size();
    }
}
