package com.minecopilot.client;

import com.minecopilot.config.VoiceConfig;

import javax.sound.sampled.AudioFormat;
import javax.sound.sampled.AudioInputStream;
import javax.sound.sampled.AudioSystem;
import javax.sound.sampled.Clip;
import javax.sound.sampled.DataLine;
import java.io.ByteArrayInputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;

/**
 * Texto -> fala.
 *
 * <p>Provedores: {@code local} (usa o sintetizador do sistema via linha de comando
 * quando disponivel) ou {@code openai}/{@code custom} (endpoint HTTP que devolve
 * audio). Sem servico configurado, informa o motivo e nao quebra o chat.</p>
 */
public final class TextToSpeech {
    private static Clip currentClip;

    private TextToSpeech() {}

    /** Sintetiza e reproduz; retorna mensagem de erro (vazia se tocou). */
    public static String speak(String text) {
        if (text == null || text.isBlank()) return "";
        if (!VoiceConfig.enabled()) return "Voz desabilitada nas configuracoes";
        String provider = VoiceConfig.ttsProvider();
        try {
            return switch (provider) {
                case "openai", "custom" -> speakRemote(text);
                case "local" -> speakLocal(text);
                default -> "Provedor de voz desconhecido: " + provider;
            };
        } catch (Exception e) {
            return "Falha ao falar: " + e.getMessage();
        }
    }

    private static String speakLocal(String text) {
        String os = System.getProperty("os.name", "").toLowerCase(java.util.Locale.ROOT);
        try {
            ProcessBuilder pb;
            if (os.contains("win")) {
                String escaped = text.replace("'", "''");
                pb = new ProcessBuilder("powershell", "-NoProfile", "-Command",
                        "Add-Type -AssemblyName System.Speech; " +
                                "$s = New-Object System.Speech.Synthesis.SpeechSynthesizer; " +
                                "$s.Rate = 0; $s.Speak('" + escaped + "')");
            } else if (os.contains("mac")) {
                pb = new ProcessBuilder("say", text);
            } else {
                pb = new ProcessBuilder("sh", "-c", "command -v espeak >/dev/null && espeak \"$0\" || "
                        + "command -v spd-say >/dev/null && spd-say \"$0\" || exit 3", text);
            }
            pb.redirectErrorStream(true);
            Process process = pb.start();
            int code = process.waitFor();
            return code == 0 ? "" : "Sintetizador local indisponivel neste sistema (codigo " + code + ")";
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return "Fala interrompida";
        } catch (java.io.IOException e) {
            return "Nenhum sintetizador local encontrado; configure um servico TTS";
        }
    }

    private static String speakRemote(String text) throws Exception {
        String endpoint = VoiceConfig.ttsEndpoint();
        if (endpoint.isBlank()) {
            endpoint = "https://api.openai.com/v1/audio/speech";
        }
        String key = ClientSecrets.get("openai");
        if (key.isBlank()) return "API Key de voz nao configurada";

        String body = com.minecopilot.util.Json.COMPACT.toJson(java.util.Map.of(
                "model", "tts-1",
                "voice", VoiceConfig.ttsVoice(),
                "input", text,
                "response_format", "wav"));

        HttpRequest request = HttpRequest.newBuilder(URI.create(endpoint))
                .timeout(Duration.ofSeconds(60))
                .header("Authorization", "Bearer " + key)
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(body, StandardCharsets.UTF_8))
                .build();
        HttpResponse<byte[]> response = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(20)).build()
                .send(request, HttpResponse.BodyHandlers.ofByteArray());
        if (response.statusCode() >= 300) {
            return "Servico de voz respondeu HTTP " + response.statusCode();
        }
        playWav(response.body());
        return "";
    }

    private static void playWav(byte[] wav) throws Exception {
        stop();
        AudioInputStream stream = AudioSystem.getAudioInputStream(new ByteArrayInputStream(wav));
        AudioFormat format = stream.getFormat();
        DataLine.Info info = new DataLine.Info(Clip.class, format);
        if (!AudioSystem.isLineSupported(info)) {
            // Formato exotico: tenta converter para 16-bit PCM.
            AudioFormat target = new AudioFormat(AudioFormat.Encoding.PCM_SIGNED,
                    format.getSampleRate(), 16, format.getChannels(),
                    format.getChannels() * 2, format.getSampleRate(), false);
            stream = AudioSystem.getAudioInputStream(target, stream);
        }
        Clip clip = AudioSystem.getClip();
        clip.open(stream);
        clip.start();
        currentClip = clip;
    }

    /** Para a fala em andamento (usado pela tecla de emergencia). */
    public static void stop() {
        Clip clip = currentClip;
        if (clip != null) {
            clip.stop();
            clip.close();
            currentClip = null;
        }
    }
}
