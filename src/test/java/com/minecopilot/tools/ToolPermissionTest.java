package com.minecopilot.tools;

import com.minecopilot.security.PermissionLevel;
import com.minecopilot.security.PermissionManager;
import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** Confirmacao por argumentos: uma ferramenta generica pode exigir mais para acoes perigosas. */
class ToolPermissionTest {

    /** Ferramenta de teste que declara um nivel fixo e outro dependente do argumento. */
    private record FakeTool(PermissionLevel fixed, PermissionLevel whenDangerous) implements CopilotTool {
        @Override
        public String name() {
            return "fake";
        }

        @Override
        public String description() {
            return "teste";
        }

        @Override
        public String parametersSchema() {
            return "{\"type\":\"object\",\"properties\":{\"acao\":{\"type\":\"string\"}}}";
        }

        @Override
        public PermissionLevel permission() {
            return fixed;
        }

        @Override
        public PermissionLevel permission(Map<String, Object> arguments) {
            return "perigoso".equals(arguments.get("acao")) ? whenDangerous : fixed;
        }

        @Override
        public ToolResult execute(ToolContext context, Map<String, Object> arguments) {
            return ToolResult.ok("ok");
        }
    }

    @Test
    void defaultPermissionIgnoresArguments() {
        CopilotTool tool = new FakeTool(PermissionLevel.READ, PermissionLevel.WORLD_MODIFY);
        assertEquals(PermissionLevel.READ, tool.permission(Map.of("acao", "seguro")));
    }

    @Test
    void dynamicPermissionRaisesForDangerousAction() {
        CopilotTool tool = new FakeTool(PermissionLevel.ACT, PermissionLevel.WORLD_MODIFY);
        assertEquals(PermissionLevel.ACT, tool.permission(Map.of("acao", "leve")));
        assertEquals(PermissionLevel.WORLD_MODIFY, tool.permission(Map.of("acao", "perigoso")));
    }

    @Test
    void approvalReportsPendingUntilThePlayerAnswers() {
        // O teto do servico (config tools.maxPermission) precisa cobrir o nivel pedido.
        PermissionManager manager = new PermissionManager(PermissionLevel.WORLD_MODIFY);
        java.util.concurrent.atomic.AtomicReference<PermissionManager.PendingAction> captured =
                new java.util.concurrent.atomic.AtomicReference<>();
        manager.setConfirmationHandler(captured::set);
        java.util.concurrent.atomic.AtomicBoolean ran = new java.util.concurrent.atomic.AtomicBoolean();

        PermissionManager.Approval approval = manager.requestApproval("minar",
                PermissionLevel.WORLD_MODIFY, "quebrar bloco", null, () -> ran.set(true), reason -> {});

        assertEquals(PermissionManager.Approval.PENDING, approval);
        assertEquals("minar", captured.get().toolName());
        // Nada roda antes do jogador responder.
        assertEquals(false, ran.get());
        captured.get().onApproved().run();
        assertEquals(true, ran.get());
    }

    @Test
    void actionAboveTheCeilingIsDeniedBeforeAnyConfirmation() {
        PermissionManager manager = new PermissionManager(PermissionLevel.ACT);
        java.util.concurrent.atomic.AtomicBoolean asked = new java.util.concurrent.atomic.AtomicBoolean();
        manager.setConfirmationHandler(action -> asked.set(true));

        PermissionManager.Approval approval = manager.requestApproval("minar",
                PermissionLevel.WORLD_MODIFY, "quebrar bloco", null, () -> {}, reason -> {});

        assertEquals(PermissionManager.Approval.DENIED, approval);
        assertEquals(false, asked.get());
    }

    @Test
    void approvalWithoutHandlerIsDeniedInsteadOfGuessed() {
        PermissionManager manager = new PermissionManager(PermissionLevel.DANGEROUS);
        PermissionManager.Approval approval = manager.requestApproval("minar",
                PermissionLevel.WORLD_MODIFY, "quebrar bloco", null, () -> {}, reason -> {});
        assertEquals(PermissionManager.Approval.DENIED, approval);
    }
}
