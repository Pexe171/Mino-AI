package com.minecopilot.knowledge;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Busca hibrida: textual (palavras-chave com pontuacao) e semantica
 * (similaridade de cosseno quando ha embeddings).
 *
 * <p>Sem embeddings, a busca textual continua funcionando normalmente: a
 * semantica e um enriquecimento opcional, nunca um requisito.</p>
 */
public final class KnowledgeSearch {
    public record Hit(KnowledgeEntry entry, double score, String reason) {}

    private final Map<String, KnowledgeEntry> entries = new LinkedHashMap<>();
    private final Map<String, List<Double>> embeddings = new LinkedHashMap<>();
    private final KnowledgeIndex index = new KnowledgeIndex();

    public synchronized void put(KnowledgeEntry entry) {
        entries.put(entry.id(), entry);
        index.add(entry);
    }

    public synchronized void putEmbedding(String id, List<Double> embedding) {
        if (entries.containsKey(id) && embedding != null && !embedding.isEmpty()) {
            embeddings.put(id, List.copyOf(embedding));
        }
    }

    public synchronized void remove(String id) {
        entries.remove(id);
        embeddings.remove(id);
        index.remove(id);
    }

    public synchronized void clear() {
        entries.clear();
        embeddings.clear();
        index.clear();
    }

    public synchronized int size() {
        return entries.size();
    }

    public synchronized List<Hit> search(String query, int limit) {
        List<Hit> out = new ArrayList<>();
        for (Hit hit : index.search(query, limit)) {
            out.add(new Hit(entries.get(hit.entry().id()), hit.score(), hit.reason()));
        }
        return out;
    }

    public synchronized List<Hit> searchSemantic(List<Double> queryEmbedding, int limit) {
        if (queryEmbedding == null || queryEmbedding.isEmpty()) return List.of();
        CosineIndex cosine = new CosineIndex();
        embeddings.forEach(cosine::add);
        List<Hit> out = new ArrayList<>();
        for (var scored : cosine.search(queryEmbedding, limit)) {
            KnowledgeEntry entry = entries.get(scored.id());
            if (entry != null) out.add(new Hit(entry, scored.score(), "semantica"));
        }
        return out;
    }

    /** Busca combinada: semantica quando disponivel, textual sempre. */
    public synchronized List<Hit> hybrid(String query, List<Double> queryEmbedding, int limit) {
        Map<String, Hit> merged = new LinkedHashMap<>();
        for (Hit hit : search(query, limit * 2)) merged.put(hit.entry().id(), hit);
        if (queryEmbedding != null && !queryEmbedding.isEmpty()) {
            for (Hit hit : searchSemantic(queryEmbedding, limit * 2)) {
                Hit existing = merged.get(hit.entry().id());
                if (existing == null || existing.score() < hit.score()) {
                    merged.put(hit.entry().id(), hit);
                }
            }
        }
        List<Hit> all = new ArrayList<>(merged.values());
        all.sort((a, b) -> Double.compare(b.score(), a.score()));
        return all.subList(0, Math.min(limit, all.size()));
    }

    /** Fatos resumidos para injetar no prompt. */
    public synchronized String summarize(List<Hit> hits, int maxChars) {
        StringBuilder sb = new StringBuilder();
        for (Hit hit : hits) {
            KnowledgeEntry e = hit.entry();
            String line = "- [" + e.kind().label() + "] " + e.title()
                    + " (" + e.modId() + (e.modVersion().isBlank() ? "" : " " + e.modVersion()) + ")\n";
            if (sb.length() + line.length() > maxChars) break;
            sb.append(line);
        }
        return sb.toString().trim();
    }

    /** Indice textual invertido simples, com pontuacao por campo. */
    static final class KnowledgeIndex {
        private final Map<String, List<KnowledgeEntry>> byToken = new LinkedHashMap<>();
        private final Map<String, KnowledgeEntry> byId = new LinkedHashMap<>();

        void add(KnowledgeEntry entry) {
            byId.put(entry.id(), entry);
            for (String token : tokens(entry.searchableText())) {
                byToken.computeIfAbsent(token, k -> new ArrayList<>()).add(entry);
            }
        }

        void remove(String id) {
            KnowledgeEntry entry = byId.remove(id);
            if (entry == null) return;
            for (String token : tokens(entry.searchableText())) {
                List<KnowledgeEntry> list = byToken.get(token);
                if (list != null) {
                    list.removeIf(e -> e.id().equals(id));
                    if (list.isEmpty()) byToken.remove(token);
                }
            }
        }

        void clear() {
            byToken.clear();
            byId.clear();
        }

        List<Hit> search(String query, int limit) {
            Map<String, Double> scores = new LinkedHashMap<>();
            Map<String, String> reasons = new LinkedHashMap<>();
            for (String token : tokens(query)) {
                List<KnowledgeEntry> matches = byToken.get(token);
                if (matches == null) {
                    // prefixo: "cobal" casa "cobalt"
                    for (Map.Entry<String, List<KnowledgeEntry>> e : byToken.entrySet()) {
                        if (e.getKey().startsWith(token) && token.length() >= 3) {
                            for (KnowledgeEntry entry : e.getValue()) {
                                scores.merge(entry.id(), 0.5, Double::sum);
                                reasons.putIfAbsent(entry.id(), "prefixo");
                            }
                        }
                    }
                    continue;
                }
                for (KnowledgeEntry entry : matches) {
                    double weight = token.length() >= 4 ? 1.0 : 0.5;
                    if (entry.title().toLowerCase(Locale.ROOT).contains(token)) weight += 1.0;
                    scores.merge(entry.id(), weight, Double::sum);
                    reasons.putIfAbsent(entry.id(), "texto");
                }
            }
            List<Hit> hits = new ArrayList<>();
            scores.forEach((id, score) -> {
                KnowledgeEntry entry = byId.get(id);
                if (entry != null) hits.add(new Hit(entry, score, reasons.getOrDefault(id, "texto")));
            });
            hits.sort((a, b) -> Double.compare(b.score(), a.score()));
            return hits.subList(0, Math.min(limit, hits.size()));
        }

        static List<String> tokens(String text) {
            List<String> out = new ArrayList<>();
            if (text == null) return out;
            StringBuilder current = new StringBuilder();
            for (char c : text.toLowerCase(Locale.ROOT).toCharArray()) {
                if (Character.isLetterOrDigit(c)) {
                    current.append(c);
                } else if (current.length() > 0) {
                    if (current.length() > 1) out.add(current.toString());
                    current.setLength(0);
                }
            }
            if (current.length() > 1) out.add(current.toString());
            return out;
        }
    }

    /** Cosseno local, reutilizado para embeddings de conhecimento. */
    static final class CosineIndex {
        private final Map<String, double[]> vectors = new LinkedHashMap<>();

        void add(String id, List<Double> embedding) {
            double[] v = new double[embedding.size()];
            for (int i = 0; i < v.length; i++) v[i] = embedding.get(i);
            vectors.put(id, v);
        }

        List<VectorIndexScored> search(List<Double> query, int limit) {
            if (query == null || query.isEmpty()) return List.of();
            double[] q = new double[query.size()];
            for (int i = 0; i < q.length; i++) q[i] = query.get(i);
            List<VectorIndexScored> out = new ArrayList<>();
            for (var entry : vectors.entrySet()) {
                double[] v = entry.getValue();
                if (v.length != q.length) continue;
                double dot = 0;
                double nq = 0;
                double nv = 0;
                for (int i = 0; i < q.length; i++) {
                    dot += q[i] * v[i];
                    nq += q[i] * q[i];
                    nv += v[i] * v[i];
                }
                if (nq == 0 || nv == 0) continue;
                out.add(new VectorIndexScored(entry.getKey(), dot / (Math.sqrt(nq) * Math.sqrt(nv))));
            }
            out.sort((a, b) -> Double.compare(b.score(), a.score()));
            return out.subList(0, Math.min(limit, out.size()));
        }
    }

    record VectorIndexScored(String id, double score) {}
}
