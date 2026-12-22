package com.minecopilot.tools;

import com.minecopilot.provider.ToolDefinition;
import com.minecopilot.security.PermissionLevel;
import com.minecopilot.security.PermissionManager;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/** Registro central das ferramentas disponiveis. */
public final class ToolRegistry {
    private final Map<String, CopilotTool> tools = new LinkedHashMap<>();
    private final PermissionManager permissions;

    public ToolRegistry(PermissionManager permissions) {
        this.permissions = permissions;
    }

    public synchronized void register(CopilotTool tool) {
        tools.put(tool.name(), tool);
    }

    public synchronized Optional<CopilotTool> get(String name) {
        return Optional.ofNullable(tools.get(name));
    }

    public synchronized List<CopilotTool> all() {
        return List.copyOf(tools.values());
    }

    /** Definicoes no formato enviado ao modelo. */
    public synchronized List<ToolDefinition> definitions(PermissionLevel limit) {
        return tools.values().stream()
                .filter(t -> t.permission().atMost(limit))
                .map(t -> new ToolDefinition(t.name(), t.description(), t.parametersSchema()))
                .toList();
    }

    public PermissionManager permissions() {
        return permissions;
    }
}
