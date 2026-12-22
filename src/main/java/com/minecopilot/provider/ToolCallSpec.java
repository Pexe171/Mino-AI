package com.minecopilot.provider;

import java.util.Objects;

/**
 * Chamada de ferramenta solicitada pelo modelo.
 *
 * <p>{@code argumentsJson} e o objeto JSON cru devolvido pela API; ele so e
 * interpretado depois de validado contra o schema da ferramenta.</p>
 */
public record ToolCallSpec(String id, String name, String argumentsJson) {
    public ToolCallSpec {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(name, "name");
        argumentsJson = argumentsJson == null || argumentsJson.isBlank() ? "{}" : argumentsJson;
    }
}
