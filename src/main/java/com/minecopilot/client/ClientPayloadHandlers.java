package com.minecopilot.client;

import com.minecopilot.net.AssistantReplyPayload;
import com.minecopilot.net.ConfirmRequestPayload;
import net.neoforged.neoforge.network.handling.IPayloadContext;

import java.util.ArrayList;
import java.util.List;

/** Recebe respostas do servidor no cliente e atualiza a tela aberta. */
public final class ClientPayloadHandlers {
    private static final List<ChatEntry> HISTORY = new ArrayList<>();
    private static volatile boolean thinking;
    private static volatile String pendingConfirmation = "";
    private static long deadline;
    private static volatile ProviderStatus LAST_STATUS;

    private ClientPayloadHandlers() {}

    public static void handleReply(AssistantReplyPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> {
            switch (payload.kind()) {
                case "progress" -> {
                    thinking = true;
                    append(new ChatEntry(ChatEntry.Kind.SYSTEM, payload.text(), ""));
                }
                case "response" -> {
                    pendingConfirmation = "";
                    thinking = false;
                    append(new ChatEntry(ChatEntry.Kind.ASSISTANT, payload.text(), payload.actions()));
                    if (!payload.metrics().isBlank()) {
                        ClientStatusBar.setMetrics(payload.metrics());
                    }
                    if (com.minecopilot.config.VoiceConfig.autoSpeak()) {
                        speakInBackground(payload.text());
                    }
                }
                case "error" -> {
                    pendingConfirmation = "";
                    thinking = false;
                    append(new ChatEntry(ChatEntry.Kind.ERROR, payload.text(), ""));
                }
                default -> {
                    // tipo desconhecido: ignore para compatibilidade futura
                }
            }
            refreshScreen();
        });
    }

    /** O servidor pede o "sim" ou "nao" do jogador antes de uma acao perigosa. */
    public static void handleConfirmRequest(ConfirmRequestPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> {
            pendingConfirmation = payload.description();
            deadline = net.minecraft.Util.getMillis() + com.minecopilot.assistant.AssistantService.CONFIRMATION_TTL_MILLIS;
            var client = net.minecraft.client.Minecraft.getInstance();
            if (client.player != null && !(client.screen instanceof ChatScreen)) {
                var key = KeyBindings.OPEN_CHAT.getTranslatedKeyMessage().getString();
                client.player.displayClientMessage(net.minecraft.network.chat.Component.literal(
                        "MINO aguarda confirmação. Abra o assistente com " + key + " para revisar a ação."), false);
            }
            append(new ChatEntry(ChatEntry.Kind.CONFIRM,
                    "Confirmar: " + payload.description() + " (" + payload.toolName() + ")", ""));
            refreshScreen();
        });
    }

    /** O servidor envia o historico salvo ao abrir a tela. */
    public static void handleHistory(com.minecopilot.net.HistoryPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> {
            boolean hadAny = false;
            for (com.minecopilot.net.HistoryPayload.Entry entry : payload.entries()) {
                hadAny = true;
                append(new ChatEntry("assistant".equals(entry.role())
                        ? ChatEntry.Kind.ASSISTANT : ChatEntry.Kind.USER, entry.text(), ""));
            }
            if (!hadAny) {
                append(new ChatEntry(ChatEntry.Kind.SYSTEM,
                        "Nenhuma conversa anterior neste mundo.", ""));
            }
            refreshScreen();
        });
    }

    /** O servidor envia o estado do provedor para a tela de configuracao. */
    public static void handleProviderStatus(com.minecopilot.net.ProviderStatusPayload payload,
                                            IPayloadContext context) {
        context.enqueueWork(() -> {
            ProviderStatus latest = new ProviderStatus(payload.providerId(), payload.endpoint(),
                    payload.model(), payload.maskedKey(), payload.hasKey());
            LAST_STATUS = latest;
            if (net.minecraft.client.Minecraft.getInstance().screen instanceof ProviderConfigScreen screen) {
                screen.applyStatus(latest);
            }
        });
    }

    /** Ultimo estado recebido (usado quando a tela abre depois do pacote). */
    public static ProviderStatus lastProviderStatus() {
        return LAST_STATUS;
    }

    /** Estado de um provedor como o servidor o conhece (chave ja mascarada). */
    public record ProviderStatus(String providerId, String endpoint, String model,
                                 String maskedKey, boolean hasKey) {}

    /** Resposta a confirmacao pendente (botoes da tela). */
    static void answerConfirmation(boolean approved) {
        if (pendingConfirmation().isEmpty()) return;
        pendingConfirmation = "";
        net.neoforged.neoforge.network.PacketDistributor.sendToServer(
                new com.minecopilot.net.ConfirmationReplyPayload(approved));
        append(new ChatEntry(ChatEntry.Kind.SYSTEM,
                approved ? "Acao aprovada." : "Acao negada.", ""));
        refreshScreen();
    }

    static long secondsRemaining() {
        return Math.max(0, deadline - net.minecraft.Util.getMillis() + 999) / 1000;
    }

    static String pendingConfirmation() {
        if (!pendingConfirmation.isEmpty() && secondsRemaining() == 0) {
            pendingConfirmation = "";
            append(new ChatEntry(ChatEntry.Kind.SYSTEM, "Prazo de confirmação esgotado.", ""));
        }
        return pendingConfirmation;
    }

    private static void speakInBackground(String text) {
        Thread thread = new Thread(() -> {
            String error = TextToSpeech.speak(text);
            if (!error.isEmpty()) {
                append(new ChatEntry(ChatEntry.Kind.SYSTEM, error, ""));
            }
        }, "MineCopilot-TTS");
        thread.setDaemon(true);
        thread.start();
    }

    private static void refreshScreen() {
        if (net.minecraft.client.Minecraft.getInstance().screen instanceof ChatScreen screen) {
            screen.refresh();
        }
    }

    static synchronized void append(ChatEntry entry) {
        HISTORY.add(entry);
        while (HISTORY.size() > 500) HISTORY.remove(0);
    }

    static synchronized List<ChatEntry> history() {
        return List.copyOf(HISTORY);
    }

    /** Limpa apenas a tela; o historico salvo no servidor e apagado a parte. */
    static synchronized void clearHistory() {
        HISTORY.clear();
    }

    static boolean isThinking() {
        return thinking;
    }

    static void setThinking(boolean value) {
        thinking = value;
        if (!value) pendingConfirmation = "";
    }
}
