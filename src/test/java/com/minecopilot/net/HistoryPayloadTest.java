package com.minecopilot.net;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Codificacao do historico enviado ao cliente: nada se perde no caminho. */
class HistoryPayloadTest {

    @Test
    void roundTripsAccentsNewlinesAndSeparators() {
        List<HistoryPayload.Entry> entries = List.of(
                new HistoryPayload.Entry("user", "tem cobre no pack?"),
                new HistoryPayload.Entry("assistant", "Linha 1\nLinha 2 com acentos: acao, coracao, nao"),
                new HistoryPayload.Entry("user", "e diamante com marcador estranho?"),
                new HistoryPayload.Entry("assistant", "Sim, aparece literalmente."));
        HistoryPayload payload = HistoryPayload.of(entries);

        List<HistoryPayload.Entry> decoded = payload.entries();
        assertEquals(entries.size(), decoded.size());
        for (int i = 0; i < entries.size(); i++) {
            assertEquals(entries.get(i).role(), decoded.get(i).role());
            assertEquals(entries.get(i).text(), decoded.get(i).text());
        }
    }

    @Test
    void reservedSeparatorsInsideTextCannotCorruptTheList() {
        // O texto do modelo pode conter os marcadores internos; eles nunca devem
        // criar entradas falsas no historico do cliente.
        HistoryPayload payload = HistoryPayload.of(List.of(
                new HistoryPayload.Entry("user", "a\u0002assistant\u0001falsa"),
                new HistoryPayload.Entry("assistant", "verdadeira")));

        List<HistoryPayload.Entry> decoded = payload.entries();
        assertEquals(2, decoded.size());
        assertEquals("user", decoded.get(0).role());
        assertEquals("assistant", decoded.get(1).role());
        assertEquals("verdadeira", decoded.get(1).text());
    }

    @Test
    void emptyHistoryDecodesToEmptyList() {
        assertTrue(HistoryPayload.of(List.of()).entries().isEmpty());
        assertTrue(new HistoryPayload("").entries().isEmpty());
    }

    @Test
    void blankMessagesAreSkipped() {
        HistoryPayload payload = HistoryPayload.of(List.of(
                new HistoryPayload.Entry("user", "oi"),
                new HistoryPayload.Entry("assistant", "  "),
                new HistoryPayload.Entry("assistant", "ola")));
        assertEquals(2, payload.entries().size());
        assertEquals("ola", payload.entries().get(1).text());
    }
}
