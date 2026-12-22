package com.minecopilot.ai;

import com.minecopilot.provider.ChatMessage;

import java.util.ArrayList;
import java.util.List;

/**
 * Monta o contexto enviado ao modelo.
 *
 * <p>Mantem o system prompt, os fatos relevantes da memoria e apenas as
 * ultimas mensagens, cortando primeiro as mais antigas. O historico completo
 * continua salvo em disco.</p>
 */
public final class ContextBuilder {
    private String systemPrompt = "";
    private final List<String> memorySnippets = new ArrayList<>();
    private final List<ChatMessage> history = new ArrayList<>();
    private int maxHistoryMessages = 24;

    public ContextBuilder systemPrompt(String prompt) {
        this.systemPrompt = prompt == null ? "" : prompt;
        return this;
    }

    public ContextBuilder memory(String snippet) {
        if (snippet != null && !snippet.isBlank()) memorySnippets.add(snippet);
        return this;
    }

    public ContextBuilder maxHistoryMessages(int max) {
        this.maxHistoryMessages = Math.max(2, max);
        return this;
    }

    public ContextBuilder history(List<ChatMessage> messages) {
        history.clear();
        history.addAll(messages);
        return this;
    }

    public ContextBuilder add(ChatMessage message) {
        history.add(message);
        return this;
    }

    public List<ChatMessage> build() {
        List<ChatMessage> out = new ArrayList<>();
        String system = systemPrompt;
        if (!memorySnippets.isEmpty()) {
            system = system + "\n\nMemoria relevante:\n- " + String.join("\n- ", memorySnippets);
        }
        if (!system.isBlank()) out.add(ChatMessage.system(system));

        int from = Math.max(0, history.size() - maxHistoryMessages);
        out.addAll(history.subList(from, history.size()));
        return out;
    }
}
