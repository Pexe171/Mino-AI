package com.minecopilot.memory;

import com.minecopilot.util.Json;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Fallback de {@link MemoryStore} em arquivo JSON.
 *
 * <p>Usado apenas quando o driver SQLite nativo nao puder ser carregado no
 * ambiente. Mantem as mesmas garantias de API, com busca vetorial em memoria.</p>
 */
public final class JsonMemoryStore implements MemoryStore {
    private final Path file;
    private final AtomicLong ids = new AtomicLong(1);
    private final List<Conversation> conversations = new ArrayList<>();
    private final List<StoredMessage> messages = new ArrayList<>();
    private final List<MemoryFact> facts = new ArrayList<>();
    private final Map<String, String> preferences = new LinkedHashMap<>();
    private final List<Goal> goals = new ArrayList<>();

    public JsonMemoryStore(Path file) {
        this.file = file;
    }

    @Override
    public void initialize() {
        if (!Files.exists(file)) return;
        try {
            var root = Json.parseObject(Files.readString(file));
            if (root.has("conversations")) {
                for (var e : root.getAsJsonArray("conversations")) {
                    var o = e.getAsJsonObject();
                    conversations.add(new Conversation(o.get("id").getAsLong(), o.get("title").getAsString(),
                            Instant.parse(o.get("createdAt").getAsString()),
                            Instant.parse(o.get("updatedAt").getAsString())));
                }
            }
            if (root.has("messages")) {
                for (var e : root.getAsJsonArray("messages")) {
                    var o = e.getAsJsonObject();
                    messages.add(new StoredMessage(o.get("id").getAsLong(), o.get("conversationId").getAsLong(),
                            o.get("role").getAsString(), o.get("content").getAsString(),
                            o.has("toolName") && !o.get("toolName").isJsonNull() ? o.get("toolName").getAsString() : null,
                            Instant.parse(o.get("createdAt").getAsString())));
                }
            }
            if (root.has("facts")) {
                for (var e : root.getAsJsonArray("facts")) {
                    var o = e.getAsJsonObject();
                    List<Double> embedding = new ArrayList<>();
                    if (o.has("embedding") && o.get("embedding").isJsonArray()) {
                        for (var x : o.getAsJsonArray("embedding")) embedding.add(x.getAsDouble());
                    }
                    facts.add(new MemoryFact(o.get("id").getAsLong(), o.get("category").getAsString(),
                            o.get("content").getAsString(), embedding,
                            Instant.parse(o.get("createdAt").getAsString())));
                }
            }
            if (root.has("preferences")) {
                root.getAsJsonObject("preferences").entrySet()
                        .forEach(e -> preferences.put(e.getKey(), e.getValue().getAsString()));
            }
            if (root.has("goals")) {
                for (var e : root.getAsJsonArray("goals")) {
                    var o = e.getAsJsonObject();
                    goals.add(new Goal(o.get("id").getAsLong(), o.get("description").getAsString(),
                            o.get("status").getAsString(),
                            o.has("note") && !o.get("note").isJsonNull() ? o.get("note").getAsString() : "",
                            Instant.parse(o.get("createdAt").getAsString()),
                            Instant.parse(o.get("updatedAt").getAsString())));
                }
            }
            long max = 1;
            for (var c : conversations) max = Math.max(max, c.id() + 1);
            for (var m : messages) max = Math.max(max, m.id() + 1);
            for (var f : facts) max = Math.max(max, f.id() + 1);
            ids.set(max);
        } catch (IOException | RuntimeException e) {
            throw new IllegalStateException("Memoria JSON corrompida em " + file, e);
        }
    }

    private synchronized void persist() {
        var root = Json.object();
        var convArr = new com.google.gson.JsonArray();
        conversations.forEach(c -> {
            var o = Json.object();
            o.addProperty("id", c.id());
            o.addProperty("title", c.title());
            o.addProperty("createdAt", c.createdAt().toString());
            o.addProperty("updatedAt", c.updatedAt().toString());
            convArr.add(o);
        });
        root.add("conversations", convArr);
        var msgArr = new com.google.gson.JsonArray();
        messages.forEach(m -> {
            var o = Json.object();
            o.addProperty("id", m.id());
            o.addProperty("conversationId", m.conversationId());
            o.addProperty("role", m.role());
            o.addProperty("content", m.content());
            if (m.toolName() != null) o.addProperty("toolName", m.toolName());
            o.addProperty("createdAt", m.createdAt().toString());
            msgArr.add(o);
        });
        root.add("messages", msgArr);
        var factArr = new com.google.gson.JsonArray();
        facts.forEach(f -> {
            var o = Json.object();
            o.addProperty("id", f.id());
            o.addProperty("category", f.category());
            o.addProperty("content", f.content());
            o.add("embedding", Json.COMPACT.toJsonTree(f.embedding()));
            o.addProperty("createdAt", f.createdAt().toString());
            factArr.add(o);
        });
        root.add("facts", factArr);
        var prefObj = Json.object();
        preferences.forEach(prefObj::addProperty);
        root.add("preferences", prefObj);
        var goalArr = new com.google.gson.JsonArray();
        goals.forEach(g -> {
            var o = Json.object();
            o.addProperty("id", g.id());
            o.addProperty("description", g.description());
            o.addProperty("status", g.status());
            o.addProperty("note", g.note());
            o.addProperty("createdAt", g.createdAt().toString());
            o.addProperty("updatedAt", g.updatedAt().toString());
            goalArr.add(o);
        });
        root.add("goals", goalArr);
        try {
            Files.createDirectories(file.getParent());
            Files.writeString(file, Json.PRETTY.toJson(root));
        } catch (IOException e) {
            throw new IllegalStateException("Falha ao salvar memoria em " + file, e);
        }
    }

    @Override
    public synchronized Conversation createConversation(String title) {
        Instant now = Instant.now();
        var c = new Conversation(ids.getAndIncrement(), title, now, now);
        conversations.add(c);
        persist();
        return c;
    }

    @Override
    public synchronized List<Conversation> conversations(int limit) {
        List<Conversation> out = new ArrayList<>(conversations);
        out.sort((a, b) -> b.updatedAt().compareTo(a.updatedAt()));
        return out.subList(0, Math.min(limit, out.size()));
    }

    @Override
    public synchronized void renameConversation(long id, String title) {
        for (int i = 0; i < conversations.size(); i++) {
            if (conversations.get(i).id() == id) {
                var c = conversations.get(i);
                conversations.set(i, new Conversation(id, title, c.createdAt(), Instant.now()));
            }
        }
        persist();
    }

    @Override
    public synchronized void deleteConversation(long id) {
        conversations.removeIf(c -> c.id() == id);
        messages.removeIf(m -> m.conversationId() == id);
        persist();
    }

    @Override
    public synchronized long appendMessage(long conversationId, String role, String content, String toolName) {
        long id = ids.getAndIncrement();
        messages.add(new StoredMessage(id, conversationId, role, content, toolName, Instant.now()));
        persist();
        return id;
    }

    @Override
    public synchronized List<StoredMessage> messages(long conversationId, int limit) {
        List<StoredMessage> out = new ArrayList<>();
        for (var m : messages) if (m.conversationId() == conversationId) out.add(m);
        return out.subList(Math.max(0, out.size() - limit), out.size());
    }

    @Override
    public synchronized void clearMessages(long conversationId) {
        messages.removeIf(m -> m.conversationId() == conversationId);
        persist();
    }

    @Override
    public synchronized long rememberFact(String category, String content, List<Double> embedding) {
        long id = ids.getAndIncrement();
        facts.add(new MemoryFact(id, category, content, embedding, Instant.now()));
        persist();
        return id;
    }

    @Override
    public synchronized List<MemoryFact> facts(String category, int limit) {
        List<MemoryFact> out = new ArrayList<>();
        for (int i = facts.size() - 1; i >= 0 && out.size() < limit; i--) {
            var f = facts.get(i);
            if (f.category().equals(category)) out.add(f);
        }
        return out;
    }

    @Override
    public synchronized List<MemoryFact> searchFacts(List<Double> embedding, int limit) {
        CosineVectorIndex index = new CosineVectorIndex();
        Map<Long, MemoryFact> byId = new LinkedHashMap<>();
        for (var f : facts) {
            if (!f.embedding().isEmpty()) {
                index.add(f.id(), f.embedding());
                byId.put(f.id(), f);
            }
        }
        List<MemoryFact> out = new ArrayList<>();
        for (var s : index.search(embedding, limit)) {
            var f = byId.get(s.id());
            if (f != null) out.add(f);
        }
        return out;
    }

    @Override
    public synchronized void forgetFact(long id) {
        facts.removeIf(f -> f.id() == id);
        persist();
    }

    @Override
    public synchronized void setPreference(String key, String value) {
        preferences.put(key, value);
        persist();
    }

    @Override
    public synchronized String preference(String key, String fallback) {
        return preferences.getOrDefault(key, fallback);
    }

    @Override
    public synchronized long createGoal(String description, String status) {
        Instant now = Instant.now();
        long id = ids.getAndIncrement();
        goals.add(new Goal(id, description, status, "", now, now));
        persist();
        return id;
    }

    @Override
    public synchronized void updateGoal(long id, String status, String note) {
        for (int i = 0; i < goals.size(); i++) {
            var g = goals.get(i);
            if (g.id() == id) {
                goals.set(i, new Goal(id, g.description(), status, note, g.createdAt(), Instant.now()));
            }
        }
        persist();
    }

    @Override
    public synchronized List<Goal> goals(String status) {
        List<Goal> out = new ArrayList<>();
        for (int i = goals.size() - 1; i >= 0; i--) {
            if (goals.get(i).status().equals(status)) out.add(goals.get(i));
        }
        return out;
    }

    @Override
    public synchronized void close() {
        persist();
    }
}
