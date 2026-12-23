package com.minecopilot.provider.http;

import com.minecopilot.provider.ProviderException;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Erros HTTP viram excecoes com o motivo informado pela API, sem vazar chaves. */
class HttpTransportErrorTest {

    @Test
    void successStatusPasses() throws ProviderException {
        HttpTransport.checkStatus(200, "{}");
    }

    @Test
    void forbiddenKeepsApiReason() {
        String body = "{\"type\":\"error\",\"error\":{\"type\":\"permission_error\","
                + "\"message\":\"The requested model 'claude-sonnet-5' is not available for this API key.\"}}";

        ProviderException error = assertThrows(ProviderException.class,
                () -> HttpTransport.checkStatus(403, body));

        assertEquals(ProviderException.Kind.AUTH, error.kind());
        assertTrue(error.getMessage().contains("not available for this API key"));
    }

    @Test
    void errorDetailRedactsSecrets() {
        String detail = HttpTransport.errorDetail(
                "{\"error\":{\"message\":\"chave sk-cosmos-abcdef123456 invalida\"}}");

        assertFalse(detail.contains("abcdef123456"));
        assertTrue(detail.contains("invalid"));
    }

    @Test
    void errorDetailHandlesNonJsonBody() {
        assertEquals("Bad Gateway", HttpTransport.errorDetail("Bad   Gateway"));
        assertEquals("", HttpTransport.errorDetail(null));
    }

    @Test
    void rateLimitKeepsReason() {
        ProviderException error = assertThrows(ProviderException.class,
                () -> HttpTransport.checkStatus(429,
                        "{\"error\":{\"message\":\"quota excedida neste minuto\"}}"));

        assertEquals(ProviderException.Kind.RATE_LIMIT, error.kind());
        assertTrue(error.getMessage().contains("quota excedida"));
    }

    @Test
    void serverErrorIsClassified() {
        ProviderException error = assertThrows(ProviderException.class,
                () -> HttpTransport.checkStatus(503, "indisponivel"));

        assertEquals(ProviderException.Kind.SERVER, error.kind());
    }
}
