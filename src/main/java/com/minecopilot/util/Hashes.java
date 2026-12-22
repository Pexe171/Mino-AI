package com.minecopilot.util;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;

/** Hashes e mascaramento de dados sensiveis. */
public final class Hashes {
    private Hashes() {}

    public static String sha256(String text) {
        return sha256Hex(text.getBytes(StandardCharsets.UTF_8));
    }

    public static String sha256Hex(byte[] data) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            return HexFormat.of().formatHex(digest.digest(data));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 indisponivel", e);
        }
    }

    /** Mascara um segredo para exibicao, mantendo apenas o inicio e o fim. */
    public static String maskSecret(String secret) {
        if (secret == null || secret.isBlank()) return "";
        String s = secret.trim();
        if (s.length() <= 8) return "****";
        return s.substring(0, 3) + "…" + s.substring(s.length() - 4);
    }
}
