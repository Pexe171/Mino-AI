package com.minecopilot.ai.usage;

import java.util.ArrayDeque;
import java.util.Deque;

/**
 * Limitador de requisicoes por minuto (janela deslizante).
 *
 * <p>Quando o limite e atingido, {@link #reserve()} devolve o tempo de espera
 * em milissegundos; quem chama decide se espera em um executor de fundo (nunca
 * na thread principal).
 */
public final class RateLimiter {
    private final int maxPerMinute;
    private final Deque<Long> timestamps = new ArrayDeque<>();

    public RateLimiter(int maxPerMinute) {
        this.maxPerMinute = maxPerMinute;
    }

    public synchronized long reserve(long nowMillis) {
        if (maxPerMinute <= 0) return 0;
        long windowStart = nowMillis - 60_000;
        while (!timestamps.isEmpty() && timestamps.peekFirst() < windowStart) {
            timestamps.pollFirst();
        }
        if (timestamps.size() >= maxPerMinute) {
            Long oldest = timestamps.peekFirst();
            return oldest == null ? 0 : (oldest + 60_000) - nowMillis;
        }
        timestamps.addLast(nowMillis);
        return 0;
    }

    public int maxPerMinute() {
        return maxPerMinute;
    }
}
