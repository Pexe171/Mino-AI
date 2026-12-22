package com.minecopilot.knowledge.adapters;

import com.minecopilot.knowledge.KnowledgeEntry;
import com.minecopilot.knowledge.KnowledgeKind;
import com.minecopilot.knowledge.ModInfo;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Adaptador generico: funciona para qualquer mod, sem integracao especifica.
 *
 * <p>Le arquivos de dados declarativos (lang, README, guias em markdown/txt e
 * TOML de configuracao) e os transforma em entradas pesquisaveis. Nunca carrega
 * classes nem executa nada do mod.</p>
 */
public final class GenericModAdapter implements ModAdapter {
    private static final int MAX_LINES_PER_FILE = 2000;

    @Override
    public String id() {
        return "generic";
    }

    @Override
    public int priority() {
        return Integer.MIN_VALUE;
    }

    @Override
    public boolean matches(ModInfo mod) {
        return true;
    }

    @Override
    public List<KnowledgeEntry> index(ModInfo mod, ModDataSource source) {
        List<KnowledgeEntry> entries = new ArrayList<>();
        entries.addAll(readLang(mod, source));
        entries.addAll(readDocs(mod, source));
        entries.addAll(readConfigs(mod, source));
        return entries;
    }

    private List<KnowledgeEntry> readLang(ModInfo mod, ModDataSource source) {
        List<KnowledgeEntry> out = new ArrayList<>();
        for (String locale : new String[]{"pt_br", "en_us"}) {
            String path = "assets/" + mod.modId() + "/lang/" + locale + ".json";
            readText(source, path).ifPresent(text -> {
                StringBuilder sb = new StringBuilder();
                try {
                    var root = com.minecopilot.util.Json.parseObject(text);
                    for (var entry : root.entrySet()) {
                        if (entry.getValue().isJsonPrimitive()) {
                            sb.append(entry.getKey()).append(" = ")
                                    .append(entry.getValue().getAsString()).append('\n');
                        }
                    }
                } catch (RuntimeException e) {
                    return;
                }
                out.add(new KnowledgeEntry(
                        mod.modId() + ":lang:" + locale, KnowledgeKind.TRANSLATION,
                        mod.modId(), mod.version(),
                        mod.name() + " (" + locale + ")",
                        sb.toString(), ""));
            });
        }
        return out;
    }

    private List<KnowledgeEntry> readDocs(ModInfo mod, ModDataSource source) {
        List<KnowledgeEntry> out = new ArrayList<>();
        for (String candidate : new String[]{"README.md", "README.txt", "readme.md", "CHANGELOG.md"}) {
            readText(source, candidate).ifPresent(text -> out.add(new KnowledgeEntry(
                    mod.modId() + ":doc:" + candidate.toLowerCase(Locale.ROOT),
                    KnowledgeKind.DOC, mod.modId(), mod.version(),
                    mod.name() + " - " + candidate,
                    truncate(text, 20_000), "")));
        }
        for (String path : source.list("META-INF/guides", ".md")) {
            readText(source, path).ifPresent(text -> out.add(new KnowledgeEntry(
                    mod.modId() + ":guide:" + path, KnowledgeKind.DOC, mod.modId(), mod.version(),
                    mod.name() + " - guia " + path, truncate(text, 20_000), "")));
        }
        return out;
    }

    private List<KnowledgeEntry> readConfigs(ModInfo mod, ModDataSource source) {
        List<KnowledgeEntry> out = new ArrayList<>();
        for (String path : source.list("META-INF", ".toml")) {
            readText(source, path).ifPresent(text -> out.add(new KnowledgeEntry(
                    mod.modId() + ":config:" + path, KnowledgeKind.CONFIG, mod.modId(), mod.version(),
                    mod.name() + " - configuracao " + path, truncate(text, 8_000), "")));
        }
        return out;
    }

    private java.util.Optional<String> readText(ModDataSource source, String path) {
        try (InputStream in = source.open(path).orElse(null)) {
            if (in == null) return java.util.Optional.empty();
            StringBuilder sb = new StringBuilder();
            int lines = 0;
            try (BufferedReader reader = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8))) {
                String line;
                while ((line = reader.readLine()) != null && lines++ < MAX_LINES_PER_FILE) {
                    sb.append(line).append('\n');
                }
            }
            return java.util.Optional.of(sb.toString());
        } catch (IOException | RuntimeException e) {
            return java.util.Optional.empty();
        }
    }

    private static String truncate(String text, int max) {
        return text.length() <= max ? text : text.substring(0, max) + "\n[...]";
    }
}
