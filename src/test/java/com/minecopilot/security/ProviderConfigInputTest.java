package com.minecopilot.security;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Higiene do que o jogador digita na tela de configuracao do provedor. */
class ProviderConfigInputTest {

    @Test
    void keyLosesWhitespaceAndLineBreaksFromPasting() {
        assertEquals("sk-abc123", ProviderConfigInput.cleanKey("  sk-abc123\r\n"));
        assertEquals("sk-abc123", ProviderConfigInput.cleanKey("sk-abc\n123"));
        assertEquals("sk-abc123", ProviderConfigInput.cleanKey("sk-abc\t123"));
    }

    @Test
    void emptyOrNullKeyBecomesEmpty() {
        assertEquals("", ProviderConfigInput.cleanKey(null));
        assertEquals("", ProviderConfigInput.cleanKey("   "));
        assertEquals("", ProviderConfigInput.cleanKey("\r\n"));
    }

    @Test
    void spacesInsideAKeyAreKept() {
        // So quebras de linha e tabs sao removidas; espaco no meio e preservado.
        assertEquals("a b", ProviderConfigInput.cleanKey(" a b "));
    }

    @Test
    void endpointAndModelAreOnlyTrimmed() {
        assertEquals("http://localhost:11434/v1", ProviderConfigInput.cleanEndpoint(" http://localhost:11434/v1 "));
        assertEquals("llama3.1", ProviderConfigInput.cleanModel(" llama3.1\n"));
        assertEquals("", ProviderConfigInput.cleanEndpoint(null));
        assertEquals("", ProviderConfigInput.cleanModel(null));
    }

    @Test
    void providerIdIsLowercaseAndTrimmed() {
        assertEquals("openai", ProviderConfigInput.cleanProviderId(" OpenAI "));
        assertEquals("", ProviderConfigInput.cleanProviderId(null));
    }

    @Test
    void lengthChecks() {
        assertFalse(ProviderConfigInput.tooLong("abc", 3));
        assertTrue(ProviderConfigInput.tooLong("abcd", 3));
        assertFalse(ProviderConfigInput.tooLong(null, 3));
    }
}
