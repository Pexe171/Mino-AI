package com.minecopilot.provider.openai;

import com.minecopilot.provider.ProviderSettings;
import com.minecopilot.provider.http.HttpTransport;

/** Provedor OpenAI. */
public final class OpenAiProvider extends OpenAiCompatibleProvider {
    public static final String ID = "openai";

    public OpenAiProvider(ProviderSettings settings, HttpTransport transport) {
        super(ID, "OpenAI", settings, transport, "https://api.openai.com/v1");
    }
}
