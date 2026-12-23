package com.minecopilot.tools;

import com.minecopilot.security.PermissionLevel;
import com.minecopilot.security.PermissionManager;
import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Validacao de schema e niveis de permissao das ferramentas. */
class ToolArgumentsTest {

    private static final String SCHEMA = """
            {"type":"object","properties":{
              "item":{"type":"string"},
              "limite":{"type":"integer","minimum":1,"maximum":10},
              "modo":{"type":"string","enum":["a","b"]},
              "ativo":{"type":"boolean"}
            },"required":["item"]}
            """;

    @Test
    void acceptsValidArguments() throws Exception {
        Map<String, Object> args = ToolArguments.validate(SCHEMA,
                "{\"item\":\"ferro\",\"limite\":5,\"modo\":\"a\",\"ativo\":true}");
        assertEquals("ferro", args.get("item"));
        assertEquals(5, args.get("limite"));
        assertEquals("a", args.get("modo"));
        assertEquals(true, args.get("ativo"));
    }

    @Test
    void rejectsMissingRequired() {
        assertThrows(ToolValidationException.class, () -> ToolArguments.validate(SCHEMA, "{}"));
    }

    @Test
    void rejectsUnknownParameter() {
        assertThrows(ToolValidationException.class,
                () -> ToolArguments.validate(SCHEMA, "{\"item\":\"x\",\"inventado\":1}"));
    }

    @Test
    void rejectsWrongType() {
        assertThrows(ToolValidationException.class,
                () -> ToolArguments.validate(SCHEMA, "{\"item\":1}"));
        assertThrows(ToolValidationException.class,
                () -> ToolArguments.validate(SCHEMA, "{\"item\":\"x\",\"limite\":\"muitos\"}"));
    }

    @Test
    void rejectsOutOfRange() {
        assertThrows(ToolValidationException.class,
                () -> ToolArguments.validate(SCHEMA, "{\"item\":\"x\",\"limite\":0}"));
        assertThrows(ToolValidationException.class,
                () -> ToolArguments.validate(SCHEMA, "{\"item\":\"x\",\"limite\":11}"));
    }

    @Test
    void rejectsInvalidEnum() {
        assertThrows(ToolValidationException.class,
                () -> ToolArguments.validate(SCHEMA, "{\"item\":\"x\",\"modo\":\"c\"}"));
    }

    @Test
    void rejectsMalformedJson() {
        assertThrows(ToolValidationException.class,
                () -> ToolArguments.validate(SCHEMA, "{nao e json"));
    }

    @Test
    void permissionLevelsOrderCorrectly() {
        assertTrue(PermissionLevel.READ.atMost(PermissionLevel.ACT));
        assertTrue(PermissionLevel.WORLD_MODIFY.atMost(PermissionLevel.DANGEROUS));
        assertEquals(4, PermissionLevel.DANGEROUS.weight());
        assertTrue(PermissionLevel.WORLD_MODIFY.requiresConfirmation());
        assertTrue(!PermissionLevel.SUGGEST.requiresConfirmation());
    }

    @Test
    void permissionManagerDeniesAboveGlobalLimit() {
        PermissionManager manager = new PermissionManager(PermissionLevel.ACT);
        assertTrue(manager.isAllowed("player_status", PermissionLevel.READ));
        assertTrue(!manager.isAllowed("break_block", PermissionLevel.WORLD_MODIFY));
    }

    @Test
    void permissionManagerRequiresConfirmationForWorldChanges() {
        PermissionManager manager = new PermissionManager(PermissionLevel.DANGEROUS);
        java.util.concurrent.atomic.AtomicBoolean approved = new java.util.concurrent.atomic.AtomicBoolean();
        manager.setConfirmationHandler(action -> approved.set(true));

        PermissionManager.Approval ranImmediately = manager.requestApproval("break_block",
                PermissionLevel.WORLD_MODIFY, "quebrar bloco", () -> {});

        assertEquals(PermissionManager.Approval.PENDING, ranImmediately);
        assertTrue(approved.get());
    }

    @Test
    void toolResultSerializesToModelContent() {
        String content = ToolResult.ok("consulta feita", "{\"vida\":20}").toModelContent();
        assertTrue(content.contains("\"status\":\"ok\""));
        assertTrue(content.contains("\"vida\":20"));
        assertTrue(ToolResult.denied("sem permissao").toModelContent().contains("denied"));
    }
}
