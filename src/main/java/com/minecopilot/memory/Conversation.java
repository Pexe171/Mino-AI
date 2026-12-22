package com.minecopilot.memory;

import java.time.Instant;

/** Uma conversa persistida. */
public record Conversation(long id, String title, Instant createdAt, Instant updatedAt) {}
