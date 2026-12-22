package com.minecopilot.provider.openai;

import com.minecopilot.provider.ProviderException;

/**
 * Encapsula uma {@link ProviderException} para atravessar APIs que nao
 * permitem excecoes checadas ({@code CompletableFuture}).
 */
public class ProviderRuntimeException extends RuntimeException {
    public ProviderRuntimeException(ProviderException cause) {
        super(cause.getMessage(), cause);
    }

    public ProviderException providerException() {
        Throwable cause = getCause();
        if (cause instanceof ProviderException pe) return pe;
        return new ProviderException(ProviderException.Kind.OTHER, getMessage(), this);
    }
}
