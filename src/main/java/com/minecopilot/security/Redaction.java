package com.minecopilot.security;

/**
 * Politica de redacao de dados sensiveis em textos que vao para log ou UI.
 *
 * <p>Remove padroes tipicos de chave (sk-..., Bearer ..., chaves longas) para
 * que mensagens de erro de bibliotecas externas nunca vazem credenciais.</p>
 */
public final class Redaction {
    private static final String[] PREFIXES = {"sk-", "sk_", "Bearer ", "AIza", "xoxb-", "ghp_"};

    private Redaction() {}

    public static String redact(String text) {
        if (text == null || text.isEmpty()) return "";
        String out = text;
        for (String prefix : PREFIXES) {
            out = redactTokens(out, prefix);
        }
        return out;
    }

    private static String redactTokens(String text, String prefix) {
        int index = text.indexOf(prefix);
        if (index < 0) return text;
        StringBuilder sb = new StringBuilder(text);
        while (index >= 0) {
            int end = index + prefix.length();
            while (end < sb.length() && !Character.isWhitespace(sb.charAt(end))
                    && sb.charAt(end) != '"' && sb.charAt(end) != '\'') {
                end++;
            }
            if (end - index > prefix.length() + 6) {
                sb.replace(index + prefix.length(), end, "****");
            }
            index = sb.indexOf(prefix, index + prefix.length() + 4);
        }
        return sb.toString();
    }
}
