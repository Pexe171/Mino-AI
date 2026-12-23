package com.minecopilot.tools.builtin;

import com.minecopilot.ServerLifecycle;
import com.minecopilot.companion.CompanionSkill;
import com.minecopilot.config.GeneralConfig;
import com.minecopilot.security.PermissionLevel;
import com.minecopilot.tools.*;

import java.util.Map;
import java.util.concurrent.CompletableFuture;

public final class AgentTaskTool implements CopilotTool {
    @Override
    public String name() {
        return "agent_task";
    }

    @Override
    public String description() {
        return "Executa com o robô MINO. caminhar exige x,z; minerar exige bloco (id), x,y,z e usa "
                + "max_blocos em veia conectada; coletar aceita item (id), raio e max_itens. "
                + "Quantidades padrão 1. retomar exige id da tarefa pausada. Consulte companion_status.";
    }

    @Override
    public String parametersSchema() {
        return """
                {"type":"object","properties":{
                  "acao":{"type":"string","enum":["caminhar","minerar","coletar","retomar"]},
                  "x":{"type":"integer"},"y":{"type":"integer"},"z":{"type":"integer"},
                  "max_blocos":{"type":"integer","minimum":1,"maximum":64},
                  "raio":{"type":"integer","minimum":2,"maximum":32},
                  "max_itens":{"type":"integer","minimum":1,"maximum":256},
                  "item":{"type":"string"},"bloco":{"type":"string"},"id":{"type":"string"}
                },"required":["acao"]}
                """;
    }

    @Override
    public PermissionLevel permission() {
        return PermissionLevel.ACT;
    }

    @Override
    public void validate(Map<String, Object> args) throws ToolValidationException {
        String action = (String) args.get("acao");
        if (("minerar".equals(action) || "caminhar".equals(action))
                && (!args.containsKey("x") || !args.containsKey("z"))) {
            throw new ToolValidationException("Faltam x e z");
        }
        if ("minerar".equals(action) && (!args.containsKey("y") || !(args.get("bloco") instanceof String block)
                || block.isBlank())) throw new ToolValidationException("Faltam y e bloco");
        if ("minerar".equals(action) && !GeneralConfig.allowMining()) {
            throw new ToolValidationException("Mineração desativada em config/minecopilot-general.toml [autonomy] allowMining=false. Não repita a solicitação.");
        }
        if ("retomar".equals(action)) {
            try { java.util.UUID.fromString((String) args.getOrDefault("id", "")); }
            catch (IllegalArgumentException bad) { throw new ToolValidationException("ID de tarefa inválido"); }
        }
        for (String key : new String[]{"bloco", "item"}) {
            if (args.get(key) instanceof String id && (id.length() > 256 || !id.matches("[a-z0-9_.-]+:[a-z0-9_./-]+"))) {
                throw new ToolValidationException("Use um identificador como minecraft:stone");
            }
        }
    }

    @Override
    public PermissionLevel permission(Map<String,Object> args) {
        String action = (String) args.get("acao");
        return "retomar".equals(action) ? PermissionLevel.WORLD_MODIFY : CompanionSkill.find(action).permission;
    }

    @Override
    public String describeAction(Map<String,Object> args) {
        if ("retomar".equals(args.get("acao"))) return "Retomar tarefa pausada " + args.get("id");
        return "MINO vai minerar até " + args.getOrDefault("max_blocos",1) + " " + args.get("bloco")
                + " em " + args.get("x") + ", " + args.get("y") + ", " + args.get("z")
                + ", incluindo blocos conectados até " + GeneralConfig.mineRadius() + " blocos do alvo.";
    }

    @Override
    public ToolResult execute(ToolContext context, Map<String, Object> args) {
        return ToolResult.error("Use o executor assíncrono para ações físicas");
    }

    @Override
    public CompletableFuture<ToolResult> executeAsync(ToolContext context, Map<String,Object> args) {
        var service = ServerLifecycle.get(context.player().getServer());
        if (service == null || !GeneralConfig.autonomyEnabled()) {
            return CompletableFuture.completedFuture(ToolResult.denied("Autonomia indisponível"));
        }
        return service.tasks().start(context, args);
    }
}
