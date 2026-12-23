package com.minecopilot.companion;

import com.minecopilot.security.PermissionLevel;

import java.util.List;

/** Closed registry. Only compiled actions are executable. */
public enum CompanionSkill {
    WALK("caminhar", PermissionLevel.ACT, "x,z e destino seguro", "navegar", "confirmar posição"),
    GATHER("coletar", PermissionLevel.ACT, "espaço e item disponível", "localizar", "aproximar", "transferir"),
    MINE("minerar", PermissionLevel.WORLD_MODIFY, "x,y,z, autorização e ferramenta", "validar", "aproximar", "quebrar", "recolher");

    public String description() {
        return switch (this) {
            case WALK -> "Navegar até coordenadas verificadas";
            case GATHER -> "Transferir itens soltos para a mochila";
            case MINE -> "Quebrar blocos autorizados e recolher drops";
        };
    }

    public List<String> tools() { return List.of("companion_status", "scan_surroundings", "agent_task"); }

    public final String id;
    public final PermissionLevel permission;
    public final String requirements;
    public final List<String> steps;

    CompanionSkill(String id, PermissionLevel permission, String requirements, String... steps) {
        this.id = id;
        this.permission = permission;
        this.requirements = requirements;
        this.steps = List.of(steps);
    }

    public static CompanionSkill find(String name) {
        for (var skill : values()) if (skill.id.equals(name)) return skill;
        throw new IllegalArgumentException("Habilidade indisponível: " + name);
    }
}
