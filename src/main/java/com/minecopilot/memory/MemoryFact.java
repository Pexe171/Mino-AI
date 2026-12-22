package com.minecopilot.memory;

import java.time.Instant;
import java.util.List;

/**
 * Um fato de longo prazo (nao uma mensagem): preferencia, descoberta do modpack
 * ou conhecimento ensinado pelo jogador.
 */
public record MemoryFact(long id, String category, String content, List<Double> embedding,
                         Instant createdAt) {
    public MemoryFact {
        embedding = embedding == null ? List.of() : List.copyOf(embedding);
    }
}
