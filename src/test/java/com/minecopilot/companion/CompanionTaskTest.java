package com.minecopilot.companion;

import com.minecopilot.security.PermissionLevel;
import com.minecopilot.tools.ToolArguments;
import com.minecopilot.tools.ToolResult;
import com.minecopilot.tools.ToolValidationException;
import com.minecopilot.tools.builtin.AgentTaskTool;
import org.junit.jupiter.api.Test;

import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class CompanionTaskTest {
    private final AgentTaskTool tool = new AgentTaskTool();

    @Test
    void rejectsFractionalAndOverflowCoordinates() {
        for (String x : new String[]{"1.9", "-2147483649", "2147483648", "1e400"}) {
            assertThrows(ToolValidationException.class, () -> ToolArguments.validate(tool.parametersSchema(),
                    "{\"acao\":\"caminhar\",\"x\":" + x + ",\"z\":0}"));
        }
    }

    @Test
    void rejectsIncompleteOrUnknownActions() {
        assertThrows(ToolValidationException.class, () -> tool.validate(Map.of("acao","caminhar")));
        assertThrows(ToolValidationException.class, () -> tool.validate(Map.of("acao","minerar","x",1,"z",2)));
        assertThrows(ToolValidationException.class, () -> tool.validate(Map.of("acao","retomar","id","bad")));
        assertThrows(ToolValidationException.class, () -> tool.validate(Map.of("acao","coletar","item","*")));
        assertThrows(ToolValidationException.class, () -> ToolArguments.validate(tool.parametersSchema(),
                "{\"acao\":\"instalar\"}"));
    }

    @Test
    void miningAndResumptionRequireWorldPermission() {
        assertEquals(PermissionLevel.WORLD_MODIFY,tool.permission(Map.of("acao","minerar")));
        assertEquals(PermissionLevel.WORLD_MODIFY,tool.permission(Map.of("acao","retomar")));
        assertEquals(PermissionLevel.ACT,tool.permission(Map.of("acao","coletar")));
    }

    @Test
    void rejectsUnverifiedCompletion() {
        var task = new CompanionTask();
        task.skill = "coletar";
        task.resource = "minecraft:apple";
        task.requested = task.progress = 6;
        task.state = CompanionTask.State.COMPLETED;
        task.received.put(task.resource,2);
        assertFalse(task.result().isOk());
        assertTrue(task.result().dataJson().contains("FAILED"));
        task.received.put(task.resource,6);
        assertTrue(task.result().isOk());
        task.uncertain = true;
        assertFalse(task.result().isOk());
    }

    @Test
    void requiresReceiptsForEveryBlockAndNoPendingDrops() {
        var task = new CompanionTask();
        task.skill = "minerar";
        task.requested = task.progress = 2;
        task.targets.addAll(java.util.List.of(1L,2L));
        task.state = CompanionTask.State.COMPLETED;
        task.received.put("minecraft:cobblestone",2);
        task.collectedBlocks = 1;
        assertFalse(task.result().isOk());
        task.collectedBlocks++;
        task.pendingDrops.add(new CompanionTask.Drop(UUID.randomUUID(),"minecraft:cobblestone",1));
        assertFalse(task.result().isOk());
        task.pendingDrops.clear();
        assertTrue(task.result().isOk());
    }

    @Test
    void terminalStatesNeverBecomeSuccessByQuantityAlone() {
        var task = new CompanionTask();
        task.skill = "caminhar";
        task.requested = task.progress = 1;
        task.targets.add(42L);
        task.state = CompanionTask.State.COMPLETED;
        assertFalse(task.result().isOk());
        task.arrived = true;
        for (var state : CompanionTask.State.values()) {
            task.state = state;
            assertEquals(state == CompanionTask.State.COMPLETED, task.result().isOk());
            if (state == CompanionTask.State.CANCELLED) assertEquals(ToolResult.Status.CANCELLED,task.result().status());
        }
    }
}
