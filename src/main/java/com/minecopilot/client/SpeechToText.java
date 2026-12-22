package com.minecopilot.client;

import com.minecopilot.config.VoiceConfig;

import javax.sound.sampled.AudioFormat;
import java.io.ByteArrayOutputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.UUID;

/**
 * Fala -> texto com provedores intercambiaveis.
 *
 * <p>Provedores: {@code openai} (whisper-1 e equivalentes compativeis),
 * {@code groq}, {@code deepgram} e {@code custom} (endpoint do usuario).
 * Quando nenhum esta configurado, retorna erro explicativo em vez de fingir
 * reconhecimento.</p>
 */
public final class SpeechToText {
    private SpeechToText() {}

    public static String transcribe(byte[] wavAudio, AudioFormat format, long durationMillis)
            throws Exception {
        String provider = VoiceConfig.sttProvider();
        if ("local".equals(provider)) {
            throw new IllegalStateException("Nenhum motor local de reconhecimento disponivel; "
                    + "configure um servico de voz nas opcoes");
        }
        String endpoint = VoiceConfig.sttEndpoint();
        if (endpoint.isBlank()) {
            endpoint = switch (provider) {
                case "openai" -> "https://api.openai.com/v1/audio/transcriptions";
                case "groq" -> "https://api.groq.com/openai/v1/audio/transcriptions";
                case "deepgram" -> "https://api.deepgram.com/v1/listen";
                default -> "";
            };
        }
        if (endpoint.isBlank()) {
            throw new IllegalStateException("Endpoint de transcricao nao configurado");
        }
        String apiKey = com.minecopilot.client.ClientSecrets.get(provider);
        if (apiKey.isBlank()) {
            throw new IllegalStateException("API Key de voz nao configurada para " + provider);
        }

        byte[] wav = toWav(wavAudio, format);
        String boundary = "----MineCopilot" + UUID.randomUUID();
        ByteArrayOutputStream body = new ByteArrayOutputStream();
        writeField(body, boundary, "model", VoiceConfig.sttModel());
        if (!VoiceConfig.sttLanguage().isBlank()) {
            writeField(body, boundary, "language", VoiceConfig.sttLanguage());
        }
        body.write(("--" + boundary + "\r\n"
                + "Content-Disposition: form-data; name=\"file\"; filename=\"audio.wav\"\r\n"
                + "Content-Type: audio/wav\r\n\r\n").getBytes(StandardCharsets.UTF_8));
        body.write(wav);
        body.write(("\r\n--" + boundary + "--\r\n").getBytes(StandardCharsets.UTF_8));

        HttpRequest request = HttpRequest.newBuilder(URI.create(endpoint))
                .timeout(Duration.ofSeconds(60))
                .header("Authorization", "Bearer " + apiKey)
                .header("Content-Type", "multipart/form-data; boundary=" + boundary)
                .POST(HttpRequest.BodyPublishers.ofByteArray(body.toByteArray()))
                .build();
        HttpResponse<String> response = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(20)).build()
                .send(request, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
        if (response.statusCode() >= 300) {
            throw new IllegalStateException("Servico de voz respondeu HTTP " + response.statusCode());
        }
        var root = com.minecopilot.util.Json.parseObject(response.body());
        String text = root.has("text") ? root.get("text").getAsString() : "";
        if (VoiceConfig.autoTranslate()) {
            text = Translation.toPortugueseIfNeeded(text);
        }
        return text;
    }

    private static void writeField(ByteArrayOutputStream out, String boundary, String name, String value)
            throws java.io.IOException {
        out.write(("--" + boundary + "\r\nContent-Disposition: form-data; name=\"" + name
                + "\"\r\n\r\n" + value + "\r\n").getBytes(StandardCharsets.UTF_8));
    }

    static byte[] toWav(byte[] pcm, AudioFormat format) {
        int dataLength = pcm.length;
        int byteRate = (int) format.getSampleRate() * format.getFrameSize();
        ByteArrayOutputStream out = new ByteArrayOutputStream(44 + dataLength);
        try {
            out.write("RIFF".getBytes(StandardCharsets.US_ASCII));
            writeIntLE(out, 36 + dataLength);
            out.write("WAVE".getBytes(StandardCharsets.US_ASCII));
            out.write("fmt ".getBytes(StandardCharsets.US_ASCII));
            writeIntLE(out, 16);
            writeShortLE(out, 1); // PCM
            writeShortLE(out, format.getChannels());
            writeIntLE(out, (int) format.getSampleRate());
            writeIntLE(out, byteRate);
            writeShortLE(out, format.getFrameSize());
            writeShortLE(out, format.getSampleSizeInBits());
            out.write("data".getBytes(StandardCharsets.US_ASCII));
            writeIntLE(out, dataLength);
            out.write(pcm);
        } catch (java.io.IOException e) {
            throw new IllegalStateException(e);
        }
        return out.toByteArray();
    }

    private static void writeIntLE(ByteArrayOutputStream out, int value) {
        out.write(value & 0xFF);
        out.write((value >> 8) & 0xFF);
        out.write((value >> 16) & 0xFF);
        out.write((value >> 24) & 0xFF);
    }

    private static void writeShortLE(ByteArrayOutputStream out, int value) {
        out.write(value & 0xFF);
        out.write((value >> 8) & 0xFF);
    }
}
