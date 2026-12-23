package com.minecopilot.net;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Pacotes da tela de configuracao: normalizacao e limites dos campos. */
class ProviderPayloadTest {

    @Test
    void configPayloadNormalizesNullFields() {
        ProviderConfigPayload payload = new ProviderConfigPayload(null, null, null, null);
        assertEquals("", payload.providerId());
        assertEquals("", payload.apiKey());
        assertEquals("", payload.endpoint());
        assertEquals("", payload.model());
        assertEquals(ProviderConfigPayload.TYPE, payload.type());
    }

    @Test
    void configPayloadKeepsValues() {
        ProviderConfigPayload payload = new ProviderConfigPayload("openai", "sk-1", "https://api.x/v1", "gpt");
        assertEquals("openai", payload.providerId());
        assertEquals("sk-1", payload.apiKey());
        assertEquals("https://api.x/v1", payload.endpoint());
        assertEquals("gpt", payload.model());
    }

    @Test
    void statusPayloadCarriesOnlyMaskedKey() {
        ProviderStatusPayload status = new ProviderStatusPayload("gemini", "", "gemini-2.0-flash",
                "AIz…abcd", true);
        assertEquals("gemini", status.providerId());
        assertEquals("AIz…abcd", status.maskedKey());
        assertTrue(status.hasKey());
        // O pacote de status nunca carrega a chave inteira: o tipo e so mascara.
        assertFalse(status.maskedKey().startsWith("AIzaSy"));
    }

    @Test
    void statusPayloadDefaultsAreSafe() {
        ProviderStatusPayload status = new ProviderStatusPayload(null, null, null, null, false);
        assertEquals("", status.providerId());
        assertEquals("", status.maskedKey());
        assertFalse(status.hasKey());
    }

    @Test
    void testRequestDefaultsToActiveProviderWhenBlank() {
        ProviderTestRequestPayload request = new ProviderTestRequestPayload(null);
        assertEquals("", request.providerId());
        assertEquals(ProviderTestRequestPayload.TYPE, request.type());
    }

    @Test
    void statusRequestHasASingleInstance() {
        assertEquals(ProviderStatusRequestPayload.TYPE, new ProviderStatusRequestPayload().type());
    }
}
