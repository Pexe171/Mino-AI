package com.minecopilot.provider;

import java.util.List;
import java.util.Objects;

/**
 * Uma mensagem do historico de conversa.
 *
 * <p>Mensagens de assistente podem carregar chamadas de ferramenta; mensagens
 * de {@link ChatRole#TOOL} carregam o resultado de uma chamada em
 * {@code toolCallId}.</p>
 */
public record ChatMessage(
        ChatRole role,
        String content,
        List<ToolCallSpec> toolCalls,
        String toolCallId,
        String toolName
) {
    public ChatMessage {
        Objects.requireNonNull(role, "role");
        content = content == null ? "" : content;
        toolCalls = toolCalls == null ? List.of() : List.copyOf(toolCalls);
    }

    public static ChatMessage system(String content) {
        return new ChatMessage(ChatRole.SYSTEM, content, List.of(), null, null);
    }

    public static ChatMessage user(String content) {
        return new ChatMessage(ChatRole.USER, content, List.of(), null, null);
    }

    public static ChatMessage assistant(String content) {
        return new ChatMessage(ChatRole.ASSISTANT, content, List.of(), null, null);
    }

    public static ChatMessage assistantWithToolCalls(String content, List<ToolCallSpec> calls) {
        return new ChatMessage(ChatRole.ASSISTANT, content, calls, null, null);
    }

    public static ChatMessage toolResult(String toolCallId, String toolName, String content) {
        return new ChatMessage(ChatRole.TOOL, content, List.of(), toolCallId, toolName);
    }
}
