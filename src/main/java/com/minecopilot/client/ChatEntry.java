package com.minecopilot.client;

/** Uma linha exibida no chat do MineCopilot. */
public record ChatEntry(Kind kind, String text, String actions) {
    public enum Kind { USER, ASSISTANT, SYSTEM, ERROR, CONFIRM }
}
