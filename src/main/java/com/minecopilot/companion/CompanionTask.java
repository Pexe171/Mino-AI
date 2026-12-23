package com.minecopilot.companion;

import com.minecopilot.tools.ToolResult;
import com.minecopilot.util.Json;
import java.util.*;

public final class CompanionTask {
    public enum State { CREATED, PLANNING, WAITING, EXECUTING, PAUSED, COMPLETED, FAILED, CANCELLED }

    public final UUID id = UUID.randomUUID();
    public final long created = System.currentTimeMillis();
    public UUID owner;
    public UUID companion;
    public String goal;
    public String dimension;
    public long origin;
    public String skill;
    public String resource = "";
    public List<String> steps;
    public List<Long> targets = new ArrayList<>();
    public record Drop(UUID id, String item, int count) {}
    public List<Drop> pendingDrops = new ArrayList<>();
    public int requested;
    public int progress;
    public int radius;
    public int ticks;
    public final Map<String,Integer> received = new TreeMap<>();
    public State state = State.CREATED;
    public String reason = "";
    public String step = "";
    public boolean uncertain;

    public boolean active() {
        return switch (state) {
            case CREATED, PLANNING, WAITING, EXECUTING -> true;
            default -> false;
        };
    }

    public void pause(String message) {
        state = State.PAUSED;
        reason = message;
    }

    public boolean evidenceComplete() {
        if (uncertain || requested <= 0 || progress != requested || !pendingDrops.isEmpty() || skill == null) return false;
        return switch (skill) {
            case "caminhar" -> targets.size() == 1 && progress == 1 && arrived;
            case "minerar" -> targets.size() == requested && collectedBlocks == progress && !received.isEmpty();
            case "coletar" -> received.values().stream().mapToInt(Integer::intValue).sum() == requested
                    && (resource.isBlank() || received.getOrDefault(resource,0) == requested);
            default -> false;
        };
    }

    boolean arrived;
    int collectedBlocks;

    public ToolResult result() {
        State reported = state == State.COMPLETED && !evidenceComplete() ? State.FAILED : state;
        String detail = reported == state ? reason : "Sem evidência de conclusão";
        var info = Json.object();
        info.addProperty("id", id.toString());
        info.addProperty("estado", reported.name());
        info.addProperty("recurso", resource);
        if (skill != null) {
            var action = CompanionSkill.find(skill);
            info.addProperty("requisitos", action.requirements);
            info.addProperty("descricao", action.description());
            info.addProperty("permissao", action.permission.name());
            info.add("ferramentas", Json.COMPACT.toJsonTree(action.tools()));
        }
        info.addProperty("acao", skill);
        info.addProperty("etapa", step);
        info.add("plano", Json.COMPACT.toJsonTree(steps));
        info.addProperty("solicitado", requested);
        info.addProperty("progresso", progress);
        info.addProperty("motivo", detail);
        info.add("recebido", Json.COMPACT.toJsonTree(received));
        var status = switch (reported) {
            case COMPLETED -> ToolResult.Status.OK;
            case CANCELLED -> ToolResult.Status.CANCELLED;
            default -> ToolResult.Status.ERROR;
        };
        String summary = skill + " " + reported + " (" + progress + "/" + requested + ") "
                + detail + " | Recebido: " + received;
        return new ToolResult(status, summary, Json.toJson(info));
    }
}
