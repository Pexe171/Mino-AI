package com.minecopilot.assistant;

import com.minecopilot.memory.Conversation;
import com.minecopilot.memory.Goal;
import com.minecopilot.memory.JsonMemoryStore;
import com.minecopilot.memory.MemoryFact;
import com.minecopilot.memory.MemoryStore;
import com.minecopilot.memory.StoredMessage;
import com.minecopilot.net.HistoryPayload;
import com.minecopilot.provider.ChatMessage;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Historico de conversa: a pergunta sempre chega ao modelo, pares de ferramenta
 * nunca voltam, e a conversa sobrevive a reinicio do armazenamento.
 */
class ConversationHistoryTest {
    @TempDir
    Path tempDir;

    private MemoryStore memory;
    private ConversationHistory history;
    private long conversationId;

    @BeforeEach
    void setUp() {
        memory = new JsonMemoryStore(tempDir.resolve("memory.json"));
        memory.initialize();
        history = new ConversationHistory(memory);
        Conversation conversation = memory.createConversation("teste");
        conversationId = conversation.id();
    }

    @AfterEach
    void tearDown() throws Exception {
        memory.close();
    }

    @Test
    void questionIsSavedAndReturnedInOrder() {
        history.forPrompt(conversationId, "primeira", 10);
        history.appendAnswer(conversationId, "resposta 1");
        List<ChatMessage> messages = history.forPrompt(conversationId, "segunda", 10);

        assertEquals(3, messages.size());
        assertEquals("primeira", messages.get(0).content());
        assertEquals("resposta 1", messages.get(1).content());
        assertEquals("segunda", messages.get(2).content());
    }

    @Test
    void toolAndSystemMessagesAreNotResentToTheModel() {
        history.append(conversationId, "tool", "resultado bruto", "search_items");
        history.append(conversationId, "system", "instrucao antiga", null);
        history.append(conversationId, "assistant", "resposta", null);

        List<String> contents = history.forPrompt(conversationId, "nova pergunta", 10)
                .stream().map(ChatMessage::content).toList();

        assertTrue(contents.contains("resposta"));
        assertTrue(contents.contains("nova pergunta"));
        assertTrue(contents.stream().noneMatch(c -> c.contains("resultado bruto")));
        assertTrue(contents.stream().noneMatch(c -> c.contains("instrucao antiga")));
    }

    @Test
    void limitKeepsTheMostRecentMessages() {
        for (int i = 0; i < 20; i++) {
            history.append(conversationId, i % 2 == 0 ? "user" : "assistant", "msg " + i, null);
        }
        List<ChatMessage> messages = history.forPrompt(conversationId, "ultima", 5);

        assertEquals(5, messages.size());
        assertEquals("msg 16", messages.get(0).content());
        assertEquals("msg 17", messages.get(1).content());
        assertEquals("ultima", messages.get(4).content());
    }

    @Test
    void questionStillSentWhenStorageFails() {
        ConversationHistory failing = new ConversationHistory(
                new FailingAppendStore(memory));
        List<ChatMessage> messages = failing.forPrompt(conversationId, "ainda deve ir", 10);

        assertEquals(1, messages.size());
        assertEquals("ainda deve ir", messages.get(0).content());
    }

    @Test
    void clearEmptiesTheConversation() {
        history.forPrompt(conversationId, "oi", 10);
        history.clear(conversationId);
        assertTrue(history.recent(conversationId, 50).isEmpty());
    }

    @Test
    void recentOnlyReturnsDisplayableRoles() {
        history.append(conversationId, "user", "pergunta", null);
        history.append(conversationId, "tool", "saida de ferramenta", "player_status");
        history.append(conversationId, "assistant", "resposta", null);

        List<HistoryPayload.Entry> entries = history.recent(conversationId, 50);
        assertEquals(2, entries.size());
        assertEquals("user", entries.get(0).role());
        assertEquals("assistant", entries.get(1).role());
    }

    /** Armazenamento que falha ao gravar mensagens, como um disco cheio. */
    private record FailingAppendStore(MemoryStore delegate) implements MemoryStore {
        @Override
        public void initialize() {
            delegate.initialize();
        }

        @Override
        public Conversation createConversation(String title) {
            return delegate.createConversation(title);
        }

        @Override
        public List<Conversation> conversations(int limit) {
            return delegate.conversations(limit);
        }

        @Override
        public void renameConversation(long id, String title) {
            delegate.renameConversation(id, title);
        }

        @Override
        public void deleteConversation(long id) {
            delegate.deleteConversation(id);
        }

        @Override
        public long appendMessage(long conversationId, String role, String content, String toolName) {
            throw new IllegalStateException("Disco cheio");
        }

        @Override
        public List<StoredMessage> messages(long conversationId, int limit) {
            return List.of();
        }

        @Override
        public void clearMessages(long conversationId) {
            delegate.clearMessages(conversationId);
        }

        @Override
        public long rememberFact(String category, String content, List<Double> embedding) {
            return delegate.rememberFact(category, content, embedding);
        }

        @Override
        public List<MemoryFact> facts(String category, int limit) {
            return delegate.facts(category, limit);
        }

        @Override
        public List<MemoryFact> searchFacts(List<Double> embedding, int limit) {
            return delegate.searchFacts(embedding, limit);
        }

        @Override
        public void forgetFact(long id) {
            delegate.forgetFact(id);
        }

        @Override
        public void setPreference(String key, String value) {
            delegate.setPreference(key, value);
        }

        @Override
        public String preference(String key, String fallback) {
            return delegate.preference(key, fallback);
        }

        @Override
        public long createGoal(String description, String status) {
            return delegate.createGoal(description, status);
        }

        @Override
        public void updateGoal(long id, String status, String note) {
            delegate.updateGoal(id, status, note);
        }

        @Override
        public List<Goal> goals(String status) {
            return delegate.goals(status);
        }

        @Override
        public void close() {
            delegate.close();
        }
    }
}
