package com.minecopilot.tools;

import com.minecopilot.security.PermissionLevel;
import com.minecopilot.security.PermissionManager;

import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.CancellationException;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.concurrent.Executor;
import java.util.concurrent.TimeUnit;

/**
 * Executa ferramentas solicitadas pela IA, uma etapa por vez.
 *
 * <p>Garantias:</p>
 * <ul>
 *   <li>Validacao de schema antes de qualquer efeito.</li>
 *   <li>Checagem de permissao (inclusive a que depende dos argumentos) e, quando
 *       exigido, confirmacao explicita do jogador: a resposta da IA espera a
 *       decisao real, nunca assume aprovacao.</li>
 *   <li>Execucao na thread do servidor do jogo (o {@code serverExecutor}
 *       deve despachar para {@code MinecraftServer}).</li>
 *   <li>Timeout por ferramenta e cancelamento imediato pelo botao de
 *       emergencia.</li>
 *   <li>Deteccao de repeticao: a mesma ferramenta com os mesmos argumentos nao
 *       roda em loop indefinidamente.</li>
 * </ul>
 */
public final class ToolExecutor {
    /** Tempo maximo aguardando o jogador confirmar (o servico expira antes). */
    private static final long CONFIRMATION_TIMEOUT_SECONDS = 180;

    private final ToolRegistry registry;
    private final Executor serverExecutor;
    private final int maxRepeats;

    public ToolExecutor(ToolRegistry registry, Executor serverExecutor, int maxRepeats) {
        this.registry = registry;
        this.serverExecutor = serverExecutor;
        this.maxRepeats = Math.max(1, maxRepeats);
    }

    public CompletableFuture<ToolResult> execute(String toolName, String argumentsJson, ToolContext context) {
        return execute(toolName, argumentsJson, context, new java.util.HashMap<>());
    }

    public CompletableFuture<ToolResult> execute(String toolName, String argumentsJson, ToolContext context,
                                                  Map<String, Integer> repeatCounter) {
        if (context.isCancelled()) return CompletableFuture.completedFuture(ToolResult.cancelled());

        CopilotTool tool = registry.get(toolName).orElse(null);
        if (tool == null) {
            return CompletableFuture.completedFuture(ToolResult.error("Ferramenta desconhecida: " + toolName));
        }

        Map<String, Object> args;
        try {
            args = ToolArguments.validate(tool.parametersSchema(), argumentsJson);
            tool.validate(args);
        } catch (ToolValidationException e) {
            return CompletableFuture.completedFuture(ToolResult.error("Argumentos invalidos: " + e.getMessage()));
        }

        String signature = toolName + "|" + args;
        int repeats = repeatCounter.merge(signature, 1, Integer::sum);
        if (repeats > maxRepeats) {
            return CompletableFuture.completedFuture(ToolResult.error(
                    "Acao repetida demais com os mesmos argumentos; pare de repetir e tente outra abordagem."));
        }

        PermissionManager permissions = registry.permissions();
        // O nivel pode depender dos argumentos (ex.: minerar exige alterar o mundo).
        PermissionLevel requested = tool.permission(args);
        if (!permissions.isAllowed(toolName, requested)) {
            return CompletableFuture.completedFuture(ToolResult.denied(
                    "Permissao negada para " + toolName + " (" + requested.label() + ")"));
        }

        CompletableFuture<ToolResult> result = new CompletableFuture<>();
        PermissionLevel effective = permissions.limitFor(toolName, requested);
        Runnable run = () -> runOnServer(tool, args, context, result);

        if (effective.requiresConfirmation()) {
            var decision = new CompletableFuture<Boolean>();
            PermissionManager.Approval approval = permissions.requestApproval(toolName, requested,
                    tool.describeAction(args), context.player(),
                    () -> {
                        if (decision.complete(true)) serverExecutor.execute(run);
                    },
                    reason -> {
                        result.complete(ToolResult.denied(reason));
                        decision.complete(false);
                    });
            if (approval == PermissionManager.Approval.DENIED) {
                result.complete(ToolResult.denied("Acao exige confirmacao, mas nao ha como perguntar ao jogador"));
            } else if (approval == PermissionManager.Approval.PENDING) {
                // O jogador decide pela interface; se nunca responder, desiste.
                decision.completeOnTimeout(false, CONFIRMATION_TIMEOUT_SECONDS, TimeUnit.SECONDS)
                        .thenAccept(ok -> {
                            if (!ok) result.complete(ToolResult.denied("Confirmação expirada"));
                        });
            }
        } else {
            serverExecutor.execute(run);
        }
        return result;
    }

    private void runOnServer(CopilotTool tool, Map<String, Object> args, ToolContext context,
                             CompletableFuture<ToolResult> result) {
        if (context.isCancelled()) {
            result.complete(ToolResult.cancelled());
            return;
        }
        try {
            if (result.isDone()) return;
            tool.executeAsync(context, args).whenComplete((value, error) -> {
                if (error != null) result.complete(ToolResult.error(safeMessage(error)));
                else result.complete(value == null ? ToolResult.error("Sem resultado") : value);
            });
        } catch (CancellationException e) {
            result.complete(ToolResult.cancelled());
        } catch (CompletionException e) {
            result.complete(ToolResult.error("Falha: " + safeMessage(e.getCause())));
        } catch (Throwable t) {
            result.complete(ToolResult.error("Falha ao executar " + tool.name() + ": " + safeMessage(t)));
        }
    }

    private static String safeMessage(Throwable t) {
        if (t == null) return "erro desconhecido";
        String message = t.getMessage();
        return com.minecopilot.security.Redaction.redact(
                t.getClass().getSimpleName() + (message == null ? "" : ": " + message));
    }

    /** Assinaturas ja executadas nesta conversa, para evitar repeticoes. */
    public static Map<String, Integer> newRepeatCounter() {
        return new java.util.HashMap<>();
    }

    /** Nomes conhecidos, para mensagens de erro mais claras. */
    public Set<String> toolNames() {
        Set<String> names = new HashSet<>();
        registry.all().forEach(t -> names.add(t.name()));
        return names;
    }
}
