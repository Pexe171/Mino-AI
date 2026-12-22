package com.minecopilot.ai;

/** Estima tokens quando a API nao informa (aproximacao por caracteres). */
public final class TokenEstimator {
    private TokenEstimator() {}

    /**
     * Aproximacao conservadora: ~4 caracteres por token em textos latinos.
     * Nunca e usada para cobrar nada; apenas para planejar o contexto.
     */
    public static int estimate(String text) {
        if (text == null || text.isEmpty()) return 0;
        return Math.max(1, (text.length() + 3) / 4);
    }

    public static int estimateMessages(java.util.List<com.minecopilot.provider.ChatMessage> messages) {
        int total = 0;
        for (var m : messages) {
            total += 4 + estimate(m.content());
            for (var call : m.toolCalls()) {
                total += estimate(call.name()) + estimate(call.argumentsJson());
            }
        }
        return total;
    }
}
