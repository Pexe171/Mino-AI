package com.minecopilot.security;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Redacao de segredos em mensagens de erro e logs. */
class RedactionTest {

    @Test
    void removesCommonKeyFormats() {
        String text = "erro com sk-abcdef1234567890 e Bearer abc.def.ghi e AIzaSy1234567890";
        String clean = Redaction.redact(text);
        assertFalse(clean.contains("sk-abcdef1234567890"));
        assertFalse(clean.contains("abc.def.ghi"));
        assertFalse(clean.contains("AIzaSy1234567890"));
        assertTrue(clean.contains("erro"));
    }

    @Test
    void keepsNormalText() {
        assertEquals("Sem conexao com a API", Redaction.redact("Sem conexao com a API"));
    }

    @Test
    void handlesNull() {
        assertEquals("", Redaction.redact(null));
    }

    private static void assertEquals(String expected, String actual) {
        org.junit.jupiter.api.Assertions.assertEquals(expected, actual);
    }
}
