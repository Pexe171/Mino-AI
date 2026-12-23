package com.minecopilot.autonomy;

import com.minecopilot.tools.AgentSession;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Fila de tarefas do agente: ordem, timeout, cancelamento e isolamento de falhas. */
class AutonomyControllerTest {

    /** Tarefa de teste que termina apos N passos. */
    private static final class FakeTask implements AgentTask {
        private final String name;
        private final int steps;
        private final List<String> log;
        private int done;
        private boolean cancelled;
        private Status endState = Status.DONE;
        private AgentSession session;

        FakeTask(String name, int steps, List<String> log) {
            this.name = name;
            this.steps = steps;
            this.log = log;
        }

        FakeTask withSession(AgentSession session) {
            this.session = session;
            return this;
        }

        FakeTask failing() {
            this.endState = Status.FAILED;
            return this;
        }

        @Override
        public String name() {
            return name;
        }

        @Override
        public void start() {
            log.add("start:" + name);
        }

        @Override
        public Status tick() {
            if (cancelled) return Status.FAILED;
            done++;
            log.add("tick:" + name + ":" + done);
            return done >= steps ? endState : Status.RUNNING;
        }

        @Override
        public String resultMessage() {
            return name + (endState == Status.DONE ? " concluido" : " falhou");
        }

        @Override
        public void cancel(String reason) {
            cancelled = true;
            log.add("cancel:" + name);
        }

        @Override
        public AgentSession session() {
            return session;
        }

        @Override
        public int timeoutTicks() {
            return 5;
        }
    }

    @Test
    void runsTasksOneAtATimeInOrder() {
        AutonomyController controller = new AutonomyController();
        List<String> log = new ArrayList<>();
        controller.submit(new FakeTask("a", 2, log));
        controller.submit(new FakeTask("b", 1, log));

        for (int i = 0; i < 10; i++) controller.tick(null);

        assertFalse(controller.isBusy());
        assertEquals(List.of("start:a", "tick:a:1", "tick:a:2", "start:b", "tick:b:1"), log);
        assertTrue(controller.lastMessage().contains("b"));
    }

    @Test
    void stopsAMidTaskAndClearsQueue() {
        AutonomyController controller = new AutonomyController();
        List<String> log = new ArrayList<>();
        controller.submit(new FakeTask("longa", 100, log));
        controller.submit(new FakeTask("proxima", 1, log));
        controller.tick(null);

        controller.stop("Interrompido pelo jogador");

        assertFalse(controller.isBusy());
        assertTrue(log.contains("cancel:longa"));
        assertEquals("Interrompido pelo jogador", controller.lastMessage());
        controller.tick(null);
        assertFalse(log.contains("start:proxima"));
    }

    @Test
    void cancelsTaskByTimeout() {
        AutonomyController controller = new AutonomyController();
        List<String> log = new ArrayList<>();
        controller.submit(new FakeTask("infinita", 1000, log));
        for (int i = 0; i < 7; i++) controller.tick(null);

        assertFalse(controller.isBusy());
        assertTrue(controller.lastMessage().contains("timeout"));
        assertTrue(log.contains("cancel:infinita"));
    }

    @Test
    void attachesSessionAndStopsItOnStop() {
        AutonomyController controller = new AutonomyController();
        AgentSession session = new AgentSession(java.util.UUID.randomUUID(), "explorar");
        controller.attach(session);
        assertEquals(session, controller.session());
        assertFalse(session.isCancelled());

        controller.stop("Fim");
        assertTrue(session.isCancelled());
        assertNull(controller.session());
    }

    @Test
    void taskSeesSessionCancellation() {
        AutonomyController controller = new AutonomyController();
        AgentSession session = new AgentSession(java.util.UUID.randomUUID(), "objetivo");
        List<String> log = new ArrayList<>();
        FakeTask task = new FakeTask("t", 100, log).withSession(session);
        controller.submit(task);
        controller.tick(null);

        session.cancel("parar");
        controller.tick(null);

        assertTrue(task.isCancelled());
    }

    @Test
    void failedTaskDoesNotStopController() {
        AutonomyController controller = new AutonomyController();
        List<String> log = new ArrayList<>();
        controller.submit(new FakeTask("ruim", 1, log).failing());
        controller.submit(new FakeTask("boa", 1, log));
        for (int i = 0; i < 4; i++) controller.tick(null);

        assertFalse(controller.isBusy());
        assertTrue(controller.lastMessage().contains("boa"));
    }
}
