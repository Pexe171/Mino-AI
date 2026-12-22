package com.minecopilot.provider;

import java.util.List;

/** Requisicao de chat enviada a um provedor. */
public record ChatRequest(
        String model,
        List<ChatMessage> messages,
        double temperature,
        int maxTokens,
        List<ToolDefinition> tools
) {
    public ChatRequest {
        messages = messages == null ? List.of() : List.copyOf(messages);
        tools = tools == null ? List.of() : List.copyOf(tools);
        if (temperature < 0) temperature = 0;
        if (temperature > 2) temperature = 2;
    }

    public static ChatRequest simple(String model, List<ChatMessage> messages) {
        return new ChatRequest(model, messages, 0.7, 1024, List.of());
    }
}
