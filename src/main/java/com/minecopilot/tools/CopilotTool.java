package com.minecopilot.tools;

import com.minecopilot.security.PermissionLevel;

import java.util.Map;

/**
 * Uma ferramenta que a IA pode solicitar.
 *
 * <p>O executor chama {@link #execute} sempre na thread correta do jogo e com
 * os parametros ja validados. Implementacoes devem ser rapidas: trabalho longo
 * deve ser delegado a executores de fundo.</p>
 */
public interface CopilotTool {
    String name();

    default void validate(Map<String, Object> arguments) throws ToolValidationException {}

    default java.util.concurrent.CompletableFuture<ToolResult> executeAsync(
            ToolContext context, Map<String,Object> arguments) {
        return java.util.concurrent.CompletableFuture.completedFuture(execute(context, arguments));
    }

    String description();

    /** Schema JSON dos parametros (JSON Schema). */
    String parametersSchema();

    PermissionLevel permission();

    ToolResult execute(ToolContext context, Map<String, Object> arguments);

    /**
     * Nivel de permissao considerando os argumentos ja validados.
     *
     * <p>Permite que uma ferramenta generica (como o agente) exija mais para
     * acoes que alteram o mundo. O padrao ignora os argumentos.</p>
     */
    default PermissionLevel permission(Map<String, Object> arguments) {
        return permission();
    }

    /** Se a ferramenta so pode rodar no servidor logico. */
    default boolean serverOnly() {
        return true;
    }

    /**
     * Descreve a acao em linguagem natural para o dialogo de confirmacao.
     */
    default String describeAction(Map<String, Object> arguments) {
        return name() + " " + arguments;
    }
}
