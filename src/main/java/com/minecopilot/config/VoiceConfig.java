package com.minecopilot.config;

import net.neoforged.neoforge.common.ModConfigSpec;

/**
 * Configuracao de voz.
 *
 * <p>O reconhecimento e a sintese sao plugaveis: por padrao o mod usa o motor
 * local (captura de microfone) e o usuario pode escolher um servico remoto.
 * Nenhum servico e obrigatorio.</p>
 */
public final class VoiceConfig {
    public static final ModConfigSpec SPEC;

    private static final ModConfigSpec.BooleanValue ENABLED;
    private static final ModConfigSpec.BooleanValue AUTO_SEND;
    private static final ModConfigSpec.ConfigValue<String> STT_PROVIDER;
    private static final ModConfigSpec.ConfigValue<String> STT_ENDPOINT;
    private static final ModConfigSpec.ConfigValue<String> STT_MODEL;
    private static final ModConfigSpec.ConfigValue<String> STT_LANGUAGE;
    private static final ModConfigSpec.ConfigValue<String> TTS_PROVIDER;
    private static final ModConfigSpec.ConfigValue<String> TTS_ENDPOINT;
    private static final ModConfigSpec.ConfigValue<String> TTS_VOICE;
    private static final ModConfigSpec.DoubleValue TTS_VOLUME;
    private static final ModConfigSpec.BooleanValue AUTO_SPEAK;
    private static final ModConfigSpec.BooleanValue AUTO_TRANSLATE;
    private static final ModConfigSpec.ConfigValue<String> MIC_DEVICE;
    private static final ModConfigSpec.IntValue MAX_RECORD_SECONDS;

    static {
        ModConfigSpec.Builder builder = new ModConfigSpec.Builder();

        builder.comment("Reconhecimento e sintese de voz").push("voice");
        ENABLED = builder.comment("Habilita entrada/saida por voz")
                .define("enabled", true);
        AUTO_SEND = builder.comment("Envia a mensagem automaticamente apos transcrever")
                .define("autoSend", false);
        AUTO_SPEAK = builder.comment("Fala em voz alta as respostas do assistente")
                .define("autoSpeak", false);
        AUTO_TRANSLATE = builder.comment("Traduz automaticamente o texto reconhecido para portugues quando necessario")
                .define("autoTranslate", true);
        MAX_RECORD_SECONDS = builder.comment("Duracao maxima de uma gravacao")
                .defineInRange("maxRecordSeconds", 60, 5, 300);
        MIC_DEVICE = builder.comment("Nome (parcial) do microfone (vazio = dispositivo padrao)")
                .define("micDevice", "");
        builder.pop();

        builder.comment("Fala -> texto (STT)").push("stt");
        STT_PROVIDER = builder.comment("local, openai, groq, deepgram ou custom")
                .define("provider", "local");
        STT_ENDPOINT = builder.comment("Endpoint da API de transcricao (vazio = padrao do provedor)")
                .define("endpoint", "");
        STT_MODEL = builder.define("model", "whisper-1");
        STT_LANGUAGE = builder.comment("Idioma esperado (vazio = deteccao automatica)")
                .define("language", "");
        builder.pop();

        builder.comment("Texto -> fala (TTS)").push("tts");
        TTS_PROVIDER = builder.comment("local, openai ou custom")
                .define("provider", "local");
        TTS_ENDPOINT = builder.define("endpoint", "");
        TTS_VOICE = builder.define("voice", "alloy");
        TTS_VOLUME = builder.defineInRange("volume", 0.8, 0.0, 1.0);
        builder.pop();

        SPEC = builder.build();
    }

    private VoiceConfig() {}

    public static boolean enabled() { return ENABLED.get(); }
    public static boolean autoSend() { return AUTO_SEND.get(); }
    public static boolean autoSpeak() { return AUTO_SPEAK.get(); }
    public static boolean autoTranslate() { return AUTO_TRANSLATE.get(); }
    public static int maxRecordSeconds() { return MAX_RECORD_SECONDS.get(); }
    public static String micDevice() { return MIC_DEVICE.get(); }
    public static String sttProvider() { return STT_PROVIDER.get(); }
    public static String sttEndpoint() { return STT_ENDPOINT.get(); }
    public static String sttModel() { return STT_MODEL.get(); }
    public static String sttLanguage() { return STT_LANGUAGE.get(); }
    public static String ttsProvider() { return TTS_PROVIDER.get(); }
    public static String ttsEndpoint() { return TTS_ENDPOINT.get(); }
    public static String ttsVoice() { return TTS_VOICE.get(); }
    public static double ttsVolume() { return TTS_VOLUME.get(); }
}
