package com.minecopilot.memory;

import java.time.Instant;

/** Um objetivo do jogador ou do agente autonomo. */
public record Goal(long id, String description, String status, String note, Instant createdAt,
                   Instant updatedAt) {}
