package com.minecopilot.memory;

import java.time.Instant;

/** Uma mensagem persistida. */
public record StoredMessage(long id, long conversationId, String role, String content,
                            String toolName, Instant createdAt) {}
