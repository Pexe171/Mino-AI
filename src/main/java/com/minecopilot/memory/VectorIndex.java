package com.minecopilot.memory;

import java.util.List;

/**
 * Indice vetorial simples em memoria, preparado para ser trocado por um banco
 * vetorial real (ex.: sqlite-vec, HNSW) sem mudar os chamadores.
 */
public interface VectorIndex {
    void add(long id, List<Double> embedding);

    void remove(long id);

    List<Scored> search(List<Double> query, int limit);

    int size();

    record Scored(long id, double score) {}
}
