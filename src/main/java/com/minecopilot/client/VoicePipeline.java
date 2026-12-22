package com.minecopilot.client;

import com.minecopilot.config.VoiceConfig;

import javax.sound.sampled.AudioFormat;
import javax.sound.sampled.AudioSystem;
import javax.sound.sampled.DataLine;
import javax.sound.sampled.TargetDataLine;
import java.io.ByteArrayOutputStream;

/**
 * Captura de audio do microfone e transcricao plugavel.
 *
 * <p>Grava enquanto a tecla estiver pressionada e entrega o audio ao provedor
 * STT configurado. Se nao houver microfone ou provedor, informa o motivo exato
 * e nao quebra o chat por texto.</p>
 */
public final class VoicePipeline {
    private static TargetDataLine line;
    private static Thread captureThread;
    private static final ByteArrayOutputStream BUFFER = new ByteArrayOutputStream();
    private static volatile String lastText;

    private VoicePipeline() {}

    public static final AudioFormat FORMAT = new AudioFormat(16000f, 16, 1, true, false);

    /** Inicia a gravacao. Retorna mensagem de erro ou string vazia em sucesso. */
    public static synchronized String start() {
        if (!VoiceConfig.enabled()) return "Entrada de voz desabilitada nas configuracoes";
        if (line != null) return "";
        try {
            DataLine.Info info = new DataLine.Info(TargetDataLine.class, FORMAT);
            if (!AudioSystem.isLineSupported(info)) {
                return "Nenhum microfone compativel encontrado";
            }
            line = (TargetDataLine) AudioSystem.getLine(info);
            line.open(FORMAT);
            line.start();
            BUFFER.reset();
            captureThread = new Thread(() -> {
                byte[] chunk = new byte[4096];
                try {
                    while (line != null && line.isOpen()) {
                        int read = line.read(chunk, 0, chunk.length);
                        if (read > 0) {
                            synchronized (BUFFER) {
                                BUFFER.write(chunk, 0, read);
                            }
                        }
                    }
                } catch (RuntimeException ignored) {
                    // linha fechada durante a leitura
                }
            }, "MineCopilot-Mic");
            captureThread.setDaemon(true);
            captureThread.start();
            return "";
        } catch (Exception e) {
            line = null;
            return "Microfone indisponivel: " + e.getMessage();
        }
    }

    /** Para a gravacao, transcreve e retorna o texto (ou mensagem de erro). */
    public static synchronized String stopAndTranscribe(long durationMillis) {
        if (line == null) return "";
        try {
            line.stop();
            line.close();
        } catch (RuntimeException ignored) {
            // ja fechado
        }
        line = null;
        if (captureThread != null) {
            try {
                captureThread.join(500);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
            captureThread = null;
        }

        byte[] audio;
        synchronized (BUFFER) {
            audio = BUFFER.toByteArray();
        }
        if (audio.length < 3200) {
            return "Gravacao curta demais";
        }
        try {
            String text = SpeechToText.transcribe(audio, FORMAT, durationMillis);
            lastText = text;
            return text == null || text.isBlank() ? "Nada reconhecido" : "";
        } catch (Exception e) {
            lastText = null;
            return "Transcricao falhou: " + e.getMessage();
        }
    }

    public static String lastText() {
        return lastText;
    }

    public static synchronized boolean isRecording() {
        return line != null;
    }

    static void insertIntoChat(String text) {
        var mc = net.minecraft.client.Minecraft.getInstance();
        if (mc.screen instanceof ChatScreen) {
            mc.setScreen(new ChatScreen());
        }
        ClientPayloadHandlers.append(new ChatEntry(ChatEntry.Kind.SYSTEM,
                "Transcricao: " + text, ""));
    }
}
