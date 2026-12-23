package com.minecopilot.net;

import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

import java.util.ArrayList;
import java.util.List;

/**
 * Servidor -> cliente: historico persistido da conversa para reabrir a tela.
 *
 * <p>As mensagens viajam codificadas em um unico texto (papeis e conteudos
 * separados por marcadores), o que mantem o pacote simples e estavel entre
 * versoes. Nada de ferramentas ou chaves e enviado.</p>
 */
public record HistoryPayload(String encoded) implements CustomPacketPayload {
    public static final Type<HistoryPayload> TYPE = new Type<>(
            ResourceLocation.fromNamespaceAndPath("minecopilot", "history"));

    public static final StreamCodec<ByteBuf, HistoryPayload> CODEC = StreamCodec.composite(
            ByteBufCodecs.stringUtf8(1_000_000), HistoryPayload::encoded,
            HistoryPayload::new);

    private static final char ENTRY = '\u0002';
    private static final char FIELD = '\u0001';

    /** Uma linha do historico: papel (user/assistant) e texto. */
    public record Entry(String role, String text) {}

    public static HistoryPayload of(List<Entry> entries) {
        StringBuilder sb = new StringBuilder();
        for (Entry entry : entries) {
            if (entry.text() == null || entry.text().isBlank()) continue;
            if (!sb.isEmpty()) sb.append(ENTRY);
            sb.append(entry.role() == null ? "" : entry.role()).append(FIELD)
                    .append(entry.text().replace(ENTRY, ' ').replace(FIELD, ' '));
        }
        return new HistoryPayload(sb.toString());
    }

    public List<Entry> entries() {
        List<Entry> out = new ArrayList<>();
        if (encoded == null || encoded.isEmpty()) return out;
        for (String chunk : encoded.split(String.valueOf(ENTRY), -1)) {
            int split = chunk.indexOf(FIELD);
            if (split < 0) continue;
            out.add(new Entry(chunk.substring(0, split), chunk.substring(split + 1)));
        }
        return out;
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
