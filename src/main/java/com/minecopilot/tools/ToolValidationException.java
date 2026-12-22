package com.minecopilot.tools;

/** Argumentos invalidos para uma ferramenta. */
public final class ToolValidationException extends Exception {
    public ToolValidationException(String message) {
        super(message);
    }
}
