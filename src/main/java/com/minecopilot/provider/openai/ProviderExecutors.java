package com.minecopilot.provider.openai;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.ThreadFactory;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Executores de rede do subsistema de IA.
 *
 * <p>Threads daemon com nome proprio para nunca impedir o jogo de fechar e
 * nunca ocupar a thread principal do Minecraft.</p>
 */
public final class ProviderExecutors {
    private static final AtomicInteger COUNTER = new AtomicInteger();
    private static volatile ExecutorService io;

    private ProviderExecutors() {}

    public static ExecutorService io() {
        ExecutorService local = io;
        if (local == null) {
            synchronized (ProviderExecutors.class) {
                local = io;
                if (local == null) {
                    local = Executors.newFixedThreadPool(4, namedFactory("MineCopilot-AI"));
                    io = local;
                }
            }
        }
        return local;
    }

    public static ThreadFactory namedFactory(String prefix) {
        return runnable -> {
            Thread thread = new Thread(runnable, prefix + "-" + COUNTER.incrementAndGet());
            thread.setDaemon(true);
            return thread;
        };
    }
}
