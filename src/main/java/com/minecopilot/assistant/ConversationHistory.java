package com.minecopilot.assistant;

import com.minecopilot.memory.MemoryStore;
import com.minecopilot.memory.StoredMessage;
import com.minecopilot.net.HistoryPayload;
import com.minecopilot.provider.ChatMessage;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Historico de conversa sobre o {@link MemoryStore}.
 *
 * <p>Regras:</p>
 * <ul>
 *   <li>a pergunta atual e gravada antes de montar o contexto, e entra no
 *       pedido mesmo se a gravacao falhar (disco cheio, banco ocupado);</li>
 *   <li>apenas mensagens de jogador e do assistente voltam ao modelo: pares de
 *       ferramenta incompletos fazem provedores reais recusarem a requisicao;</li>
 *   <li>nada aqui roda na thread principal: quem chama usa um executor de IO.</li>
 * </ul>
 */
public final class ConversationHistory {
    private final MemoryStore memory;

    public ConversationHistory(MemoryStore memory) {
        this.memory = memory;
    }

    /**
     * Grava a pergunta e devolve o historico recente pronto para o prompt.
     */
    public List<ChatMessage> forPrompt(long conversationId, String question, int maxMessages) {
        boolean saved = append(conversationId, "user", question, null);
        List<ChatMessage> out = new ArrayList<>();
        for (StoredMessage stored : memory.messages(conversationId, maxMessages)) {
            switch (role(stored)) {
                case "user" -> out.add(ChatMessage.user(stored.content()));
                case "assistant" -> out.add(ChatMessage.assistant(stored.content()));
                default -> {
                    // system/tool antigos nao sao reenviados.
                }
            }
        }
        if (!saved) out.add(ChatMessage.user(question));
        return out;
    }

    /** Grava a resposta final do assistente. */
    public void appendAnswer(long conversationId, String answer) {
        append(conversationId, "assistant", answer, null);
    }

    /** Mensagens exibiveis na tela (jogador e assistente), da mais antiga a mais recente. */
    public List<HistoryPayload.Entry> recent(long conversationId, int limit) {
        List<HistoryPayload.Entry> out = new ArrayList<>();
        for (StoredMessage stored : memory.messages(conversationId, limit)) {
            String role = role(stored);
            if (role.equals("user") || role.equals("assistant")) {
                out.add(new HistoryPayload.Entry(role, stored.content()));
            }
        }
        return out;
    }

    public void clear(long conversationId) {
        memory.clearMessages(conversationId);
    }

    /** @return true se gravou; falha nao interrompe a conversa */
    public boolean append(long conversationId, String role, String content, String toolName) {
        try {
            memory.appendMessage(conversationId, role, content == null ? "" : content, toolName);
            return true;
        } catch (RuntimeException e) {
            com.minecopilot.MineCopilot.LOGGER.warn("Falha ao gravar historico na memoria: {}", e.getMessage());
            return false;
        }
    }

    private static String role(StoredMessage stored) {
        return stored.role() == null ? "" : stored.role().toLowerCase(Locale.ROOT);
    }
}
