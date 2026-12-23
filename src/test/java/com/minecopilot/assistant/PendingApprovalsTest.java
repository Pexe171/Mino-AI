package com.minecopilot.assistant;

import org.junit.jupiter.api.Test;

import java.util.UUID;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Fluxo das confirmacoes de acoes perigosas: aprovar, negar, expirar e nunca adivinhar. */
class PendingApprovalsTest {
    private static final long TTL = 1000;

    private static PendingApprovals.Pending pending(AtomicBoolean approved, AtomicReference<String> denied) {
        return new PendingApprovals.Pending("teste", "quebrar bloco", 0,
                () -> approved.set(true), denied::set);
    }

    @Test
    void approveRunsTheAction() {
        PendingApprovals approvals = new PendingApprovals();
        UUID player = UUID.randomUUID();
        AtomicBoolean ran = new AtomicBoolean();
        AtomicReference<String> denied = new AtomicReference<>();
        assertTrue(approvals.offer(player, new PendingApprovals.Pending("t", "d", 10,
                () -> ran.set(true), denied::set)));

        assertEquals(PendingApprovals.Resolution.APPROVED, approvals.resolve(player, true, 20, TTL));
        assertTrue(ran.get());
        assertFalse(approvals.hasPending(player));
    }

    @Test
    void denyReportsTheReason() {
        PendingApprovals approvals = new PendingApprovals();
        UUID player = UUID.randomUUID();
        AtomicBoolean ran = new AtomicBoolean();
        AtomicReference<String> denied = new AtomicReference<>();
        approvals.offer(player, new PendingApprovals.Pending("t", "d", 0, () -> ran.set(true), denied::set));

        assertEquals(PendingApprovals.Resolution.DENIED, approvals.resolve(player, false, 10, TTL));
        assertFalse(ran.get());
        assertTrue(denied.get().contains("negou"));
    }

    @Test
    void expiredApprovalIsDeniedAndNotRun() {
        PendingApprovals approvals = new PendingApprovals();
        UUID player = UUID.randomUUID();
        AtomicBoolean ran = new AtomicBoolean();
        AtomicReference<String> denied = new AtomicReference<>();
        approvals.offer(player, new PendingApprovals.Pending("t", "d", 0, () -> ran.set(true), denied::set));

        assertEquals(PendingApprovals.Resolution.EXPIRED, approvals.resolve(player, true, TTL + 1, TTL));
        assertFalse(ran.get());
        assertTrue(denied.get().contains("expirada"));
    }

    @Test
    void onlyOneConfirmationPerPlayer() {
        PendingApprovals approvals = new PendingApprovals();
        UUID player = UUID.randomUUID();
        assertTrue(approvals.offer(player, pending(new AtomicBoolean(), new AtomicReference<>())));
        assertFalse(approvals.offer(player, pending(new AtomicBoolean(), new AtomicReference<>())));
        assertEquals(1, approvals.size());
    }

    @Test
    void sweepExpiresOldOnes() {
        PendingApprovals approvals = new PendingApprovals();
        UUID player = UUID.randomUUID();
        AtomicReference<String> denied = new AtomicReference<>();
        approvals.offer(player, new PendingApprovals.Pending("t", "d", 0, () -> {}, denied::set));

        assertEquals(1, approvals.sweep(TTL + 5, TTL));
        assertEquals(0, approvals.size());
        assertTrue(denied.get().contains("expirada"));
    }

    @Test
    void denyAllOnShutdown() {
        PendingApprovals approvals = new PendingApprovals();
        AtomicReference<String> denied = new AtomicReference<>();
        approvals.offer(UUID.randomUUID(), new PendingApprovals.Pending("t", "d", 0, () -> {}, denied::set));

        assertEquals(1, approvals.denyAll("Servidor encerrado"));
        assertEquals("Servidor encerrado", denied.get());
        assertEquals(0, approvals.size());
    }

    @Test
    void resolvingWithoutPendingIsHarmless() {
        PendingApprovals approvals = new PendingApprovals();
        assertEquals(PendingApprovals.Resolution.NONE, approvals.resolve(UUID.randomUUID(), true, 0, TTL));
    }
}
