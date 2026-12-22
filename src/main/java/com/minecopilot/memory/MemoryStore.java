package com.minecopilot.memory;

import java.util.List;

/**
 * Persistencia local do assistente.
 *
 * <p>Implementacoes devem ser seguras para uso concorrente e nunca bloquear a
 * thread principal do jogo: chamadas custosas acontecem nos executores.</p>
 */
public interface MemoryStore extends AutoCloseable {

    void initialize();

    // --- Conversas -------------------------------------------------------

    Conversation createConversation(String title);

    List<Conversation> conversations(int limit);

    void renameConversation(long id, String title);

    void deleteConversation(long id);

    // --- Mensagens -------------------------------------------------------

    long appendMessage(long conversationId, String role, String content, String toolName);

    List<StoredMessage> messages(long conversationId, int limit);

    void clearMessages(long conversationId);

    // --- Fatos e preferencias --------------------------------------------

    long rememberFact(String category, String content, List<Double> embedding);

    List<MemoryFact> facts(String category, int limit);

    List<MemoryFact> searchFacts(List<Double> embedding, int limit);

    void forgetFact(long id);

    void setPreference(String key, String value);

    String preference(String key, String fallback);

    // --- Objetivos -------------------------------------------------------

    long createGoal(String description, String status);

    void updateGoal(long id, String status, String note);

    List<Goal> goals(String status);

    @Override
    void close();
}
