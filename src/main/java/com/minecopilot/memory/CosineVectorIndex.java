package com.minecopilot.memory;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/** Indice vetorial por similaridade de cosseno, em memoria. */
public final class CosineVectorIndex implements VectorIndex {
    private final Map<Long, double[]> vectors = new ConcurrentHashMap<>();

    @Override
    public void add(long id, List<Double> embedding) {
        if (embedding == null || embedding.isEmpty()) return;
        double[] vector = new double[embedding.size()];
        for (int i = 0; i < vector.length; i++) {
            vector[i] = embedding.get(i);
        }
        vectors.put(id, normalize(vector));
    }

    @Override
    public void remove(long id) {
        vectors.remove(id);
    }

    @Override
    public List<Scored> search(List<Double> query, int limit) {
        if (query == null || query.isEmpty() || vectors.isEmpty()) return List.of();
        double[] q = new double[query.size()];
        for (int i = 0; i < q.length; i++) {
            q[i] = query.get(i);
        }
        q = normalize(q);
        List<Scored> scored = new ArrayList<>();
        for (Map.Entry<Long, double[]> entry : vectors.entrySet()) {
            double[] v = entry.getValue();
            if (v.length != q.length) continue;
            double dot = 0;
            for (int i = 0; i < q.length; i++) dot += q[i] * v[i];
            scored.add(new Scored(entry.getKey(), dot));
        }
        scored.sort(Comparator.comparingDouble(Scored::score).reversed());
        return scored.subList(0, Math.min(limit, scored.size()));
    }

    @Override
    public int size() {
        return vectors.size();
    }

    private static double[] normalize(double[] v) {
        double norm = 0;
        for (double x : v) norm += x * x;
        norm = Math.sqrt(norm);
        if (norm == 0) return v;
        for (int i = 0; i < v.length; i++) v[i] /= norm;
        return v;
    }
}
