package com.minecopilot.provider;

/**
 * Definicao de uma ferramenta exposta ao modelo.
 *
 * @param name        nome unico, estavel entre o registro local e o provedor
 * @param description descricao em linguagem natural do que a ferramenta faz
 * @param parameters  schema JSON dos parametros (objeto JSON no formato JSON Schema)
 */
public record ToolDefinition(String name, String description, String parameters) {
    public ToolDefinition {
        if (name == null || name.isBlank()) throw new IllegalArgumentException("nome da ferramenta vazio");
        description = description == null ? "" : description;
        parameters = parameters == null || parameters.isBlank() ? "{\"type\":\"object\",\"properties\":{}}" : parameters;
    }
}
