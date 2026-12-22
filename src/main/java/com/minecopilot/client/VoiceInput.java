package com.minecopilot.client;

import net.minecraft.client.Minecraft;

/**
 * Entrada de voz por "push to talk".
 *
 * <p>Fluxo: segurar a tecla -> captura microfone -> transcreve (STT) -> insere
 * o texto no campo de chat -> (opcional) envia. Quando nao ha microfone ou
 * servico, uma mensagem clara aparece e o chat por texto continua funcionando.</p>
 */
public final class VoiceInput {
    private static boolean wasDown;
    private static long startedAt;
    private static String pipelineMessage = "";

    private VoiceInput() {}

    public static void tick(Minecraft mc) {
        boolean down = KeyBindings.PUSH_TO_TALK.isDown();
        if (down && !wasDown) {
            startedAt = System.currentTimeMillis();
            pipelineMessage = "";
            String error = VoicePipeline.start();
            if (!error.isEmpty()) {
                pipelineMessage = error;
                ClientPayloadHandlers.append(new ChatEntry(ChatEntry.Kind.ERROR, error, ""));
            }
        } else if (!down && wasDown) {
            long duration = System.currentTimeMillis() - startedAt;
            String result = VoicePipeline.stopAndTranscribe(duration);
            if (!result.isEmpty()) {
                if (mc.screen instanceof ChatScreen && VoicePipeline.lastText() != null) {
                    VoicePipeline.insertIntoChat(VoicePipeline.lastText());
                } else if (VoicePipeline.lastText() != null) {
                    ClientPayloadHandlers.append(new ChatEntry(ChatEntry.Kind.USER, VoicePipeline.lastText(), ""));
                    net.neoforged.neoforge.network.PacketDistributor.sendToServer(
                            new com.minecopilot.net.AskPayload(VoicePipeline.lastText()));
                }
            }
        }
        wasDown = down;
    }

    public static String lastMessage() {
        return pipelineMessage;
    }
}
