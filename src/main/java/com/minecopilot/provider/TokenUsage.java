package com.minecopilot.provider;

/** Contagem de tokens informada (ou estimada) por uma requisicao. */
public record TokenUsage(int inputTokens, int outputTokens) {
    public static final TokenUsage EMPTY = new TokenUsage(0, 0);

    public int total() {
        return inputTokens + outputTokens;
    }

    public TokenUsage plus(TokenUsage other) {
        if (other == null) return this;
        return new TokenUsage(inputTokens + other.inputTokens, outputTokens + other.outputTokens);
    }
}
