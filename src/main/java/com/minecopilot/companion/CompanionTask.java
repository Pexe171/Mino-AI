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

    public ToolResult result() {
        var info = Json.object();
        info.addProperty("id", id.toString());
        info.addProperty("estado", state.name());
        info.addProperty("acao", skill);
        info.addProperty("etapa", step);
        info.add("plano", Json.COMPACT.toJsonTree(steps));
        info.addProperty("solicitado", requested);
        info.addProperty("progresso", progress);
        info.addProperty("motivo", reason);
        info.add("recebido", Json.COMPACT.toJsonTree(received));
        var status = switch (state) {
            case COMPLETED -> ToolResult.Status.OK;
            case CANCELLED -> ToolResult.Status.CANCELLED;
            default -> ToolResult.Status.ERROR;
        };
        String summary = skill + " " + state + " (" + progress + "/" + requested + ") "
                + reason + " | Recebido: " + received;
        return new ToolResult(status, summary, Json.toJson(info));
    }
}
