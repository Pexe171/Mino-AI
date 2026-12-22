package com.minecopilot.provider.openai;

import com.google.gson.JsonObject;
import com.minecopilot.provider.TokenUsage;
import com.minecopilot.util.Json;

/** Leitura do bloco {@code usage} das respostas compativeis com OpenAI. */
final class TokenUsageJson {
    private TokenUsageJson() {}

    static TokenUsage parse(JsonObject root) {
        if (!root.has("usage") || !root.get("usage").isJsonObject()) return TokenUsage.EMPTY;
        JsonObject usage = root.getAsJsonObject("usage");
        return new TokenUsage(
                Json.integer(usage, "prompt_tokens", 0),
                Json.integer(usage, "completion_tokens", 0));
    }
}
