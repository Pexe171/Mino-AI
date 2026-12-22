package com.minecopilot.ai.cache;

import com.minecopilot.provider.ChatMessage;
import com.minecopilot.provider.ChatRequest;
import com.minecopilot.provider.ToolDefinition;
import com.minecopilot.util.Hashes;

/** Constroi chaves de cache estaveis para requisicoes de IA. */
public final class CacheKeys {
    private CacheKeys() {}

    public static String forRequest(String providerId, ChatRequest request) {
        StringBuilder sb = new StringBuilder();
        sb.append(providerId).append('\u0000')
                .append(request.model()).append('\u0000')
                .append(request.temperature()).append('\u0000')
                .append(request.maxTokens()).append('\u0000');
        for (ChatMessage message : request.messages()) {
            sb.append(message.role().wireName()).append('\u0001')
                    .append(message.content()).append('\u0001')
                    .append(message.toolCallId()).append('\u0001')
                    .append(message.toolName()).append('\u0002');
            for (var call : message.toolCalls()) {
                sb.append(call.id()).append(':').append(call.name()).append(':')
                        .append(call.argumentsJson()).append('\u0003');
            }
        }
        for (ToolDefinition tool : request.tools()) {
            sb.append(tool.name()).append(tool.parameters()).append('\u0004');
        }
        return Hashes.sha256(sb.toString());
    }
}
