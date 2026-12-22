package com.minecopilot.tools;

import com.minecopilot.security.PermissionLevel;

import java.util.Map;

/**
 * Uma ferramenta que a IA pode solicitar.
 *
 * <p>O executor chama {@link #execute} sempre na thread correta do jogo e com
 * os parametros ja validados. Implementacoes devem ser rapidas: trabalho longo
 * deve ser delegado a executores de fundo.
 */
public interface CopilotTool {
    String name();

    String description();

    /** Schema JSON dos parametros (JSON Schema). */
    String parametersSchema();

    PermissionLevel permission();

    ToolResult execute(ToolContext context, Map<String, Object> arguments);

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
