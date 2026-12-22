package com.minecopilot.provider;

/** Falha de comunicacao ou de configuracao de um provedor de IA. */
public class ProviderException extends Exception {
    public enum Kind {
        /** Nenhuma chave/endpoint configurado. */
        NOT_CONFIGURED,
        /** Falha de rede, DNS ou timeout. */
        NETWORK,
        /** HTTP 401/403. */
        AUTH,
        /** HTTP 429. */
        RATE_LIMIT,
        /** HTTP 5xx ou resposta invalida. */
        SERVER,
        /** Resposta fora do formato esperado. */
        INVALID_RESPONSE,
        /** Qualquer outra falha. */
        OTHER
    }

    private final Kind kind;

    public ProviderException(Kind kind, String message) {
        super(message);
        this.kind = kind;
    }

    public ProviderException(Kind kind, String message, Throwable cause) {
        super(message, cause);
        this.kind = kind;
    }

    public Kind kind() {
        return kind;
    }
}
