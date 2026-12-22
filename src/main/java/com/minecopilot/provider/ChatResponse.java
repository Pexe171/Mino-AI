package com.minecopilot.provider;

import java.util.List;

/** Resposta de um provedor de chat. */
public record ChatResponse(
        String content,
        List<ToolCallSpec> toolCalls,
        TokenUsage usage,
        String finishReason,
        String model
) {
    public ChatResponse {
        content = content == null ? "" : content;
        toolCalls = toolCalls == null ? List.of() : List.copyOf(toolCalls);
        usage = usage == null ? TokenUsage.EMPTY : usage;
        finishReason = finishReason == null ? "" : finishReason;
    }

    public boolean hasToolCalls() {
        return !toolCalls.isEmpty();
    }
}
