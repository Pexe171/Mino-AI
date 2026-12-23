package com.minecopilot.provider.openai;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.minecopilot.provider.ChatMessage;
import com.minecopilot.provider.ChatRequest;
import com.minecopilot.provider.ToolCallSpec;
import com.minecopilot.provider.ToolDefinition;
import com.minecopilot.util.Json;

import java.util.ArrayList;
import java.util.List;

/**
 * Traducao entre o formato interno e o formato de chat completions compativel
 * com OpenAI, reaproveitado por OpenAI, Cosmos Pro e qualquer API compativel.
 */
public final class OpenAiFormat {
    private OpenAiFormat() {}

    public static JsonObject requestBody(ChatRequest request) {
        JsonObject body = new JsonObject();
        body.addProperty("model", request.model());
        body.addProperty("temperature", request.temperature());
        body.addProperty("max_tokens", request.maxTokens());

        JsonArray messages = new JsonArray();
        for (ChatMessage message : request.messages()) {
            messages.add(message(message));
        }
        body.add("messages", messages);

        if (!request.tools().isEmpty()) {
            JsonArray tools = new JsonArray();
            for (ToolDefinition tool : request.tools()) {
                JsonObject fn = new JsonObject();
                fn.addProperty("name", tool.name());
                fn.addProperty("description", tool.description());
                fn.add("parameters", Json.parse(tool.parameters()));
                JsonObject wrapper = new JsonObject();
                wrapper.addProperty("type", "function");
                wrapper.add("function", fn);
                tools.add(wrapper);
            }
            body.add("tools", tools);
            body.addProperty("tool_choice", "auto");
        }
        return body;
    }

    private static JsonObject message(ChatMessage message) {
        JsonObject out = new JsonObject();
        out.addProperty("role", message.role().wireName());
        switch (message.role()) {
            case TOOL -> {
                out.addProperty("tool_call_id", message.toolCallId() == null ? "" : message.toolCallId());
                out.addProperty("content", message.content());
            }
            case ASSISTANT -> {
                if (message.content() != null && !message.content().isEmpty()) {
                    out.addProperty("content", message.content());
                }
                if (!message.toolCalls().isEmpty()) {
                    JsonArray calls = new JsonArray();
                    for (ToolCallSpec call : message.toolCalls()) {
                        JsonObject c = new JsonObject();
                        c.addProperty("id", call.id());
                        c.addProperty("type", "function");
                        JsonObject fn = new JsonObject();
                        fn.addProperty("name", call.name());
                        fn.addProperty("arguments", call.argumentsJson());
                        c.add("function", fn);
                        calls.add(c);
                    }
                    out.add("tool_calls", calls);
                }
            }
            default -> out.addProperty("content", message.content());
        }
        return out;
    }

    public static Parsed parseResponse(JsonObject root) {
        JsonArray choices = root.has("choices") ? root.getAsJsonArray("choices") : new JsonArray();
        if (choices.isEmpty()) {
            return new Parsed("", List.of(), "", TokenUsageJson.parse(root),
                    Json.str(root, "model", ""));
        }
        JsonObject choice = choices.get(0).getAsJsonObject();
        JsonObject message = choice.has("message") ? choice.getAsJsonObject("message") : new JsonObject();
        String content = Json.str(message, "content", "");
        String finish = Json.str(choice, "finish_reason", "");
        List<ToolCallSpec> calls = new ArrayList<>();
        if (message.has("tool_calls")) {
            for (JsonElement element : message.getAsJsonArray("tool_calls")) {
                JsonObject call = element.getAsJsonObject();
                JsonObject fn = call.getAsJsonObject("function");
                calls.add(new ToolCallSpec(
                        Json.str(call, "id", "call_" + calls.size()),
                        Json.str(fn, "name", ""),
                        Json.jsonish(fn, "arguments", "{}")));
            }
        }
        String model = Json.str(root, "model", "");
        return new Parsed(content, calls, finish, TokenUsageJson.parse(root), model);
    }

    public record Parsed(String content, List<ToolCallSpec> toolCalls, String finishReason,
                         com.minecopilot.provider.TokenUsage usage, String model) {}
}
