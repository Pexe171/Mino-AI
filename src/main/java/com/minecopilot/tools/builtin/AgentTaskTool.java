package com.minecopilot.tools.builtin;

import com.minecopilot.ServerLifecycle;
import com.minecopilot.assistant.AssistantService;
import com.minecopilot.autonomy.AgentTask;
import com.minecopilot.autonomy.CombatTask;
import com.minecopilot.autonomy.GatherTask;
import com.minecopilot.autonomy.MineTask;
import com.minecopilot.autonomy.WalkTask;
import com.minecopilot.config.GeneralConfig;
import com.minecopilot.security.PermissionLevel;
import com.minecopilot.tools.AgentSession;
import com.minecopilot.tools.CopilotTool;
import com.minecopilot.tools.ToolContext;
import com.minecopilot.tools.ToolResult;
import net.minecraft.core.BlockPos;

import java.util.Map;

/**
 * Inicia uma habilidade do agente autonomo: caminhar, minerar, coletar ou combater.
 *
 * <p>A tarefa roda no servidor um passo por tick via
 * {@link com.minecopilot.autonomy.AutonomyController}. Mineracao exige permissao
 * de alteracao de mundo (confirmacao do jogador) e configuracao habilitada.</p>
 */
public final class AgentTaskTool implements CopilotTool {
    @Override
    public String name() {
        return "agent_task";
    }

    @Override
    public String description() {
        return "Inicia uma tarefa autonoma do agente e acompanha ate terminar ou ser interrompida: "
                + "acao=caminhar (x z), minerar (x y z, max_blocos), coletar (raio, max_itens) ou "
                + "combater (raio, max_abates). O jogador pode interromper a qualquer momento.";
    }

    @Override
    public String parametersSchema() {
        return """
                {"type":"object","properties":{
                  "acao":{"type":"string","enum":["caminhar","minerar","coletar","combater"]},
                  "x":{"type":"integer"},"y":{"type":"integer"},"z":{"type":"integer"},
                  "max_blocos":{"type":"integer","minimum":1,"maximum":64},
                  "raio":{"type":"integer","minimum":2,"maximum":32},
                  "max_itens":{"type":"integer","minimum":1,"maximum":256},
                  "max_abates":{"type":"integer","minimum":1,"maximum":20}
                },"required":["acao"]}
                """;
    }

    @Override
    public PermissionLevel permission() {
        return PermissionLevel.ACT;
    }

    /** Minerar quebra blocos: exige alteracao de mundo (com confirmacao). */
    @Override
    public PermissionLevel permission(Map<String, Object> arguments) {
        return "minerar".equals(String.valueOf(arguments.get("acao")))
                ? PermissionLevel.WORLD_MODIFY
                : PermissionLevel.ACT;
    }

    @Override
    public String describeAction(Map<String, Object> arguments) {
        return "Agente autonomo: " + arguments;
    }

    @Override
    public ToolResult execute(ToolContext context, Map<String, Object> arguments) {
        String action = String.valueOf(arguments.getOrDefault("acao", ""));
        AssistantService service = ServerLifecycle.get(context.player().getServer());
        if (service == null) return ToolResult.error("Servico do assistente indisponivel");
        if (!GeneralConfig.autonomyEnabled()) {
            return ToolResult.denied("Agente autonomo desativado nas configuracoes (autonomy.enabled)");
        }

        AgentSession session = context.agentSession() != null
                ? context.agentSession()
                : service.startAgent(context.player(), action);
        if (session.isCancelled()) return ToolResult.cancelled();

        AgentTask task;
        switch (action) {
            case "caminhar" -> {
                BlockPos target = new BlockPos(intArg(arguments, "x", 0),
                        intArg(arguments, "y", context.player().blockPosition().getY()),
                        intArg(arguments, "z", 0));
                task = new WalkTask(session, context.player(), target);
            }
            case "minerar" -> {
                if (!GeneralConfig.allowMining()) {
                    return ToolResult.denied(
                            "Mineracao autonoma desativada nas configuracoes (autonomy.allowMining)");
                }
                BlockPos target = new BlockPos(intArg(arguments, "x", context.player().blockPosition().getX()),
                        intArg(arguments, "y", context.player().blockPosition().getY()),
                        intArg(arguments, "z", context.player().blockPosition().getZ()));
                task = new MineTask(session, context.player(), target,
                        intArg(arguments, "max_blocos", 8));
            }
            case "coletar" -> task = new GatherTask(session, context.player(),
                    intArg(arguments, "raio", 12), intArg(arguments, "max_itens", 32));
            case "combater" -> task = new CombatTask(session, context.player(),
                    intArg(arguments, "raio", 12), intArg(arguments, "max_abates", 3));
            default -> {
                return ToolResult.error("Acao desconhecida: " + action
                        + " (use caminhar, minerar, coletar ou combater)");
            }
        }

        service.autonomy().submit(task);
        return ToolResult.ok("Tarefa '" + action + "' iniciada. Acompanhe pelo chat; use Parar agente para interromper.",
                "{\"acao\":\"" + action + "\",\"tarefa\":\"" + task.name() + "\"}");
    }

    private static int intArg(Map<String, Object> args, String key, int fallback) {
        Object value = args.get(key);
        return value instanceof Integer i ? i : value instanceof Double d ? d.intValue() : fallback;
    }
}
