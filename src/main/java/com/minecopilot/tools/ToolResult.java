package com.minecopilot.tools;

/** Resultado de uma ferramenta: sucesso com dados, falha com motivo, ou negado. */
public record ToolResult(Status status, String message, String dataJson) {
    public enum Status { OK, ERROR, DENIED, CANCELLED }

    public static ToolResult ok(String message) {
        return new ToolResult(Status.OK, message, "");
    }

    public static ToolResult ok(String message, String dataJson) {
        return new ToolResult(Status.OK, message, dataJson);
    }

    public static ToolResult error(String message) {
        return new ToolResult(Status.ERROR, message, "");
    }

    public static ToolResult denied(String message) {
        return new ToolResult(Status.DENIED, message, "");
    }

    public static ToolResult cancelled() {
        return new ToolResult(Status.CANCELLED, "Acao cancelada pelo jogador", "");
    }

    public boolean isOk() {
        return status == Status.OK;
    }

    /** Representacao enviada ao modelo como resultado da ferramenta. */
    public String toModelContent() {
        StringBuilder sb = new StringBuilder();
        sb.append("{\"status\":\"").append(status.name().toLowerCase()).append('"');
        sb.append(",\"message\":").append(com.minecopilot.util.Json.COMPACT.toJson(message));
        if (dataJson != null && !dataJson.isBlank()) {
            sb.append(",\"data\":").append(dataJson);
        }
        sb.append('}');
        return sb.toString();
    }
}
