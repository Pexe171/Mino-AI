package com.minecopilot.memory;

import com.minecopilot.util.Json;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Implementacao de {@link MemoryStore} sobre SQLite (JDBC).
 *
 * <p>Todas as operacoes sao sincronizadas em uma unica conexao: o volume de
 * dados e pequeno e a serializacao e preferivel a erros de concorrencia do
 * driver. Chamadas acontecem sempre em executores de fundo, nunca no tick.</p>
 */
public final class SqliteMemoryStore implements MemoryStore {
    private static final int SCHEMA_VERSION = 1;

    private final String jdbcUrl;
    private final Map<Long, List<Double>> embeddingCache = new ConcurrentHashMap<>();
    private Connection connection;

    public SqliteMemoryStore(java.nio.file.Path file) {
        this.jdbcUrl = "jdbc:sqlite:" + file.toAbsolutePath();
    }

    @Override
    public synchronized void initialize() {
        try {
            Class.forName("org.sqlite.JDBC");
            connection = DriverManager.getConnection(jdbcUrl);
            try (Statement st = connection.createStatement()) {
                st.execute("PRAGMA journal_mode=WAL");
                st.execute("PRAGMA synchronous=NORMAL");
                st.execute("PRAGMA foreign_keys=ON");
                st.execute("PRAGMA busy_timeout=5000");
            }
            migrate();
        } catch (Exception e) {
            throw new IllegalStateException("Falha ao abrir a memoria SQLite", e);
        }
    }

    private void migrate() throws SQLException {
        try (Statement st = connection.createStatement()) {
            st.executeUpdate("CREATE TABLE IF NOT EXISTS meta (key TEXT PRIMARY KEY, value TEXT)");
            st.executeUpdate("CREATE TABLE IF NOT EXISTS conversations (" +
                    "id INTEGER PRIMARY KEY AUTOINCREMENT, title TEXT NOT NULL, " +
                    "created_at TEXT NOT NULL, updated_at TEXT NOT NULL)");
            st.executeUpdate("CREATE TABLE IF NOT EXISTS messages (" +
                    "id INTEGER PRIMARY KEY AUTOINCREMENT, conversation_id INTEGER NOT NULL, " +
                    "role TEXT NOT NULL, content TEXT NOT NULL, tool_name TEXT, created_at TEXT NOT NULL, " +
                    "FOREIGN KEY (conversation_id) REFERENCES conversations(id) ON DELETE CASCADE)");
            st.executeUpdate("CREATE INDEX IF NOT EXISTS idx_messages_conversation " +
                    "ON messages(conversation_id, id)");
            st.executeUpdate("CREATE TABLE IF NOT EXISTS facts (" +
                    "id INTEGER PRIMARY KEY AUTOINCREMENT, category TEXT NOT NULL, content TEXT NOT NULL, " +
                    "embedding TEXT, created_at TEXT NOT NULL)");
            st.executeUpdate("CREATE TABLE IF NOT EXISTS preferences (key TEXT PRIMARY KEY, value TEXT)");
            st.executeUpdate("CREATE TABLE IF NOT EXISTS goals (" +
                    "id INTEGER PRIMARY KEY AUTOINCREMENT, description TEXT NOT NULL, status TEXT NOT NULL, " +
                    "note TEXT, created_at TEXT NOT NULL, updated_at TEXT NOT NULL)");
        }
        try (PreparedStatement ps = connection.prepareStatement(
                "INSERT INTO meta(key, value) VALUES('schema_version', ?) " +
                        "ON CONFLICT(key) DO UPDATE SET value = excluded.value")) {
            ps.setString(1, String.valueOf(SCHEMA_VERSION));
            ps.executeUpdate();
        }
    }

    @Override
    public synchronized Conversation createConversation(String title) {
        Instant now = Instant.now();
        try (PreparedStatement ps = connection.prepareStatement(
                "INSERT INTO conversations(title, created_at, updated_at) VALUES(?,?,?)",
                Statement.RETURN_GENERATED_KEYS)) {
            ps.setString(1, title);
            ps.setString(2, now.toString());
            ps.setString(3, now.toString());
            ps.executeUpdate();
            return new Conversation(lastId(ps), title, now, now);
        } catch (SQLException e) {
            throw wrap(e);
        }
    }

    @Override
    public synchronized List<Conversation> conversations(int limit) {
        List<Conversation> out = new ArrayList<>();
        try (PreparedStatement ps = connection.prepareStatement(
                "SELECT id, title, created_at, updated_at FROM conversations ORDER BY updated_at DESC LIMIT ?")) {
            ps.setInt(1, limit);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    out.add(new Conversation(rs.getLong(1), rs.getString(2),
                            Instant.parse(rs.getString(3)), Instant.parse(rs.getString(4))));
                }
            }
        } catch (SQLException e) {
            throw wrap(e);
        }
        return out;
    }

    @Override
    public synchronized void renameConversation(long id, String title) {
        execute("UPDATE conversations SET title=?, updated_at=? WHERE id=?",
                title, Instant.now().toString(), id);
    }

    @Override
    public synchronized void deleteConversation(long id) {
        execute("DELETE FROM messages WHERE conversation_id=?", id);
        execute("DELETE FROM conversations WHERE id=?", id);
    }

    @Override
    public synchronized long appendMessage(long conversationId, String role, String content, String toolName) {
        Instant now = Instant.now();
        try (PreparedStatement ps = connection.prepareStatement(
                "INSERT INTO messages(conversation_id, role, content, tool_name, created_at) VALUES(?,?,?,?,?)",
                Statement.RETURN_GENERATED_KEYS)) {
            ps.setLong(1, conversationId);
            ps.setString(2, role);
            ps.setString(3, content);
            ps.setString(4, toolName);
            ps.setString(5, now.toString());
            ps.executeUpdate();
            long id = lastId(ps);
            execute("UPDATE conversations SET updated_at=? WHERE id=?", now.toString(), conversationId);
            return id;
        } catch (SQLException e) {
            throw wrap(e);
        }
    }

    @Override
    public synchronized List<StoredMessage> messages(long conversationId, int limit) {
        List<StoredMessage> out = new ArrayList<>();
        try (PreparedStatement ps = connection.prepareStatement(
                "SELECT id, conversation_id, role, content, tool_name, created_at FROM messages " +
                        "WHERE conversation_id=? ORDER BY id DESC LIMIT ?")) {
            ps.setLong(1, conversationId);
            ps.setInt(2, limit);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    out.add(0, new StoredMessage(rs.getLong(1), rs.getLong(2), rs.getString(3),
                            rs.getString(4), rs.getString(5), Instant.parse(rs.getString(6))));
                }
            }
        } catch (SQLException e) {
            throw wrap(e);
        }
        return out;
    }

    @Override
    public synchronized void clearMessages(long conversationId) {
        execute("DELETE FROM messages WHERE conversation_id=?", conversationId);
    }

    @Override
    public synchronized long rememberFact(String category, String content, List<Double> embedding) {
        try (PreparedStatement ps = connection.prepareStatement(
                "INSERT INTO facts(category, content, embedding, created_at) VALUES(?,?,?,?)",
                Statement.RETURN_GENERATED_KEYS)) {
            ps.setString(1, category);
            ps.setString(2, content);
            ps.setString(3, embedding == null || embedding.isEmpty() ? null
                    : Json.COMPACT.toJson(embedding));
            ps.setString(4, Instant.now().toString());
            ps.executeUpdate();
            long id = lastId(ps);
            if (embedding != null && !embedding.isEmpty()) embeddingCache.put(id, List.copyOf(embedding));
            return id;
        } catch (SQLException e) {
            throw wrap(e);
        }
    }

    @Override
    public synchronized List<MemoryFact> facts(String category, int limit) {
        List<MemoryFact> out = new ArrayList<>();
        try (PreparedStatement ps = connection.prepareStatement(
                "SELECT id, category, content, embedding, created_at FROM facts " +
                        "WHERE category=? ORDER BY id DESC LIMIT ?")) {
            ps.setString(1, category);
            ps.setInt(2, limit);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) out.add(fact(rs));
            }
        } catch (SQLException e) {
            throw wrap(e);
        }
        return out;
    }

    @Override
    public synchronized List<MemoryFact> searchFacts(List<Double> embedding, int limit) {
        CosineVectorIndex index = new CosineVectorIndex();
        Map<Long, MemoryFact> byId = new java.util.HashMap<>();
        try (PreparedStatement ps = connection.prepareStatement(
                "SELECT id, category, content, embedding, created_at FROM facts WHERE embedding IS NOT NULL")) {
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    MemoryFact fact = fact(rs);
                    byId.put(fact.id(), fact);
                    index.add(fact.id(), fact.embedding());
                }
            }
        } catch (SQLException e) {
            throw wrap(e);
        }
        List<MemoryFact> out = new ArrayList<>();
        for (VectorIndex.Scored scored : index.search(embedding, limit)) {
            MemoryFact fact = byId.get(scored.id());
            if (fact != null) out.add(fact);
        }
        return out;
    }

    @Override
    public synchronized void forgetFact(long id) {
        embeddingCache.remove(id);
        execute("DELETE FROM facts WHERE id=?", id);
    }

    @Override
    public synchronized void setPreference(String key, String value) {
        try (PreparedStatement ps = connection.prepareStatement(
                "INSERT INTO preferences(key, value) VALUES(?,?) " +
                        "ON CONFLICT(key) DO UPDATE SET value = excluded.value")) {
            ps.setString(1, key);
            ps.setString(2, value);
            ps.executeUpdate();
        } catch (SQLException e) {
            throw wrap(e);
        }
    }

    @Override
    public synchronized String preference(String key, String fallback) {
        try (PreparedStatement ps = connection.prepareStatement("SELECT value FROM preferences WHERE key=?")) {
            ps.setString(1, key);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? rs.getString(1) : fallback;
            }
        } catch (SQLException e) {
            return fallback;
        }
    }

    @Override
    public synchronized long createGoal(String description, String status) {
        Instant now = Instant.now();
        try (PreparedStatement ps = connection.prepareStatement(
                "INSERT INTO goals(description, status, note, created_at, updated_at) VALUES(?,?,?,?,?)",
                Statement.RETURN_GENERATED_KEYS)) {
            ps.setString(1, description);
            ps.setString(2, status);
            ps.setString(3, "");
            ps.setString(4, now.toString());
            ps.setString(5, now.toString());
            ps.executeUpdate();
            return lastId(ps);
        } catch (SQLException e) {
            throw wrap(e);
        }
    }

    @Override
    public synchronized void updateGoal(long id, String status, String note) {
        execute("UPDATE goals SET status=?, note=?, updated_at=? WHERE id=?",
                status, note, Instant.now().toString(), id);
    }

    @Override
    public synchronized List<Goal> goals(String status) {
        List<Goal> out = new ArrayList<>();
        try (PreparedStatement ps = connection.prepareStatement(
                "SELECT id, description, status, note, created_at, updated_at FROM goals " +
                        "WHERE status=? ORDER BY id DESC")) {
            ps.setString(1, status);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    out.add(new Goal(rs.getLong(1), rs.getString(2), rs.getString(3), rs.getString(4),
                            Instant.parse(rs.getString(5)), Instant.parse(rs.getString(6))));
                }
            }
        } catch (SQLException e) {
            throw wrap(e);
        }
        return out;
    }

    @Override
    public synchronized void close() {
        try {
            if (connection != null && !connection.isClosed()) connection.close();
        } catch (SQLException ignored) {
            // fechamento best-effort
        }
        connection = null;
    }

    // --- helpers ---------------------------------------------------------

    private void execute(String sql, Object... params) {
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            for (int i = 0; i < params.length; i++) ps.setObject(i + 1, params[i]);
            ps.executeUpdate();
        } catch (SQLException e) {
            throw wrap(e);
        }
    }

    private static long lastId(PreparedStatement ps) throws SQLException {
        try (ResultSet keys = ps.getGeneratedKeys()) {
            return keys.next() ? keys.getLong(1) : -1;
        }
    }

    private MemoryFact fact(ResultSet rs) throws SQLException {
        String embeddingJson = rs.getString(4);
        List<Double> embedding = new ArrayList<>();
        if (embeddingJson != null && !embeddingJson.isBlank()) {
            for (var element : Json.parse(embeddingJson).getAsJsonArray()) {
                embedding.add(element.getAsDouble());
            }
        }
        return new MemoryFact(rs.getLong(1), rs.getString(2), rs.getString(3),
                embedding, Instant.parse(rs.getString(5)));
    }

    private static IllegalStateException wrap(SQLException e) {
        return new IllegalStateException("Erro de memoria SQLite: " + e.getMessage(), e);
    }
}
