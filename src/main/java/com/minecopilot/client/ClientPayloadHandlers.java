package com.minecopilot.client;

import com.minecopilot.net.AssistantReplyPayload;
import net.neoforged.neoforge.network.handling.IPayloadContext;

import java.util.ArrayList;
import java.util.List;

/** Recebe respostas do servidor no cliente e atualiza a tela aberta. */
public final class ClientPayloadHandlers {
    private static final List<ChatEntry> HISTORY = new ArrayList<>();
    private static volatile String pendingProvider = "";
    private static volatile boolean thinking;

    private ClientPayloadHandlers() {}

    public static void handleReply(AssistantReplyPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> {
            switch (payload.kind()) {
                case "progress" -> {
                    thinking = true;
                    append(new ChatEntry(ChatEntry.Kind.SYSTEM, payload.text(), ""));
                }
                case "response" -> {
                    thinking = false;
                    append(new ChatEntry(ChatEntry.Kind.ASSISTANT, payload.text(), payload.actions()));
                }
                case "error" -> {
                    thinking = false;
                    append(new ChatEntry(ChatEntry.Kind.ERROR, payload.text(), ""));
                }
                default -> {
                    // tipo desconhecido: ignore para compatibilidade futura
                }
            }
            if (net.minecraft.client.Minecraft.getInstance().screen instanceof ChatScreen screen) {
                screen.refresh();
            }
        });
    }

    static synchronized void append(ChatEntry entry) {
        HISTORY.add(entry);
        while (HISTORY.size() > 500) HISTORY.remove(0);
    }

    static synchronized List<ChatEntry> history() {
        return List.copyOf(HISTORY);
    }

    static synchronized void clearHistory() {
        HISTORY.clear();
    }

    static boolean isThinking() {
        return thinking;
    }

    static void setThinking(boolean value) {
        thinking = value;
    }

    public static void setPendingProvider(String provider) {
        pendingProvider = provider;
    }

    public static String providerLabel() {
        return pendingProvider;
    }
}
