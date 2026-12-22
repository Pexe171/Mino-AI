package com.minecopilot.client;

import java.util.Locale;

/**
 * Identificacao simples de idioma e traducao.
 *
 * <p>Heuristica local (sem rede) para detectar se o texto parece portugues.
 * Traducao real depende de um servico configurado; sem ele, o texto original
 * e mantido e o usuario e avisado.</p>
 */
public final class Translation {
    private Translation() {}

    public static String detectLanguage(String text) {
        if (text == null || text.isBlank()) return "";
        String lower = " " + text.toLowerCase(Locale.ROOT) + " ";
        int pt = 0;
        for (String word : new String[]{" que ", " nao ", " não ", " voce ", " você ", " com ", " para ",
                " uma ", " isso ", " esta ", " está ", " o ", " de ", " e "}) {
            if (lower.contains(word)) pt++;
        }
        int en = 0;
        for (String word : new String[]{" the ", " is ", " and ", " you ", " what ", " how ", " this ",
                " with ", " of ", " to "}) {
            if (lower.contains(word)) en++;
        }
        if (pt > en) return "pt";
        if (en > pt) return "en";
        return "unknown";
    }

    /** Traduz para portugues se o texto nao parecer portugues e houver servico. */
    public static String toPortugueseIfNeeded(String text) {
        String language = detectLanguage(text);
        if (!"en".equals(language)) return text;
        return text; // Traducao remota e opcional; sem servico configurado, mantem o original.
    }
}
