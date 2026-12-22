package com.minecopilot.knowledge.neoforge;

import com.minecopilot.knowledge.KnowledgeEntry;
import com.minecopilot.knowledge.KnowledgeKind;
import com.minecopilot.knowledge.ModInfo;
import com.minecopilot.knowledge.adapters.ModAdapter;
import com.minecopilot.knowledge.adapters.ModDataSource;

import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

/**
 * Acesso somente-leitura ao conteudo de um mod instalado.
 *
 * <p>Seguranca: abre o jar com {@link ZipFile}, lista entradas e le apenas
 * arquivos de texto declarados (JSON, TOML, lang, md, txt). Nao carrega
 * classes, nao executa codigo, nao segue caminhos fora do jar e limita o
 * tamanho de cada arquivo.</p>
 */
public final class JarModDataSource implements ModDataSource {
    private final ZipFile zip;

    public JarModDataSource(java.nio.file.Path jar) throws IOException {
        this.zip = new ZipFile(jar.toFile());
    }

    @Override
    public Optional<InputStream> open(String path) throws IOException {
        String normalized = normalize(path);
        ZipEntry entry = zip.getEntry(normalized);
        if (entry == null || entry.isDirectory() || entry.getSize() > maxBytes()) {
            return Optional.empty();
        }
        if (!isAllowed(normalized)) return Optional.empty();
        return Optional.of(zip.getInputStream(entry));
    }

    @Override
    public List<String> list(String directory, String extension) {
        String dir = normalize(directory);
        String ext = extension.toLowerCase(Locale.ROOT);
        Set<String> out = new LinkedHashSet<>();
        var entries = zip.entries();
        while (entries.hasMoreElements()) {
            ZipEntry entry = entries.nextElement();
            if (entry.isDirectory()) continue;
            String name = entry.getName();
            if ((dir.isEmpty() || name.startsWith(dir)) && name.toLowerCase(Locale.ROOT).endsWith(ext)
                    && isAllowed(name)) {
                out.add(name);
            }
        }
        List<String> list = new ArrayList<>(out);
        list.sort(String::compareTo);
        return list;
    }

    /** Garante que o caminho e relativo e nao escapa do jar. */
    private static String normalize(String path) {
        String p = path.replace('\\', '/');
        while (p.startsWith("/")) p = p.substring(1);
        if (p.contains("..")) throw new IllegalArgumentException("Caminho invalido: " + path);
        return p;
    }

    private static boolean isAllowed(String name) {
        String lower = name.toLowerCase(Locale.ROOT);
        return lower.endsWith(".json") || lower.endsWith(".toml") || lower.endsWith(".md")
                || lower.endsWith(".txt") || lower.endsWith(".lang") || lower.endsWith(".xml")
                || lower.endsWith(".yaml") || lower.endsWith(".yml") || lower.endsWith(".csv");
    }

    @Override
    public void close() throws IOException {
        zip.close();
    }
    public static List<KnowledgeEntry> indexDataFiles(ModInfo mod, ModDataSource source) {
        List<KnowledgeEntry> out = new ArrayList<>();
        if (!mod.capabilities().contains(ModInfo.Capability.RECIPES)) return out;
        for (String path : source.list("data/" + mod.modId() + "/recipe", ".json")) {
            out.add(dataEntry(mod, path, KnowledgeKind.RECIPE));
        }
        for (String path : source.list("data/" + mod.modId() + "/recipes", ".json")) {
            out.add(dataEntry(mod, path, KnowledgeKind.RECIPE));
        }
        for (String path : source.list("data/" + mod.modId() + "/tags", ".json")) {
            out.add(dataEntry(mod, path, KnowledgeKind.TAG));
        }
        return out;
    }

    private static KnowledgeEntry dataEntry(ModInfo mod, String path, KnowledgeKind kind) {
        String fileName = path.substring(path.lastIndexOf('/') + 1);
        String id = fileName.endsWith(".json") ? fileName.substring(0, fileName.length() - 5) : fileName;
        return new KnowledgeEntry(
                mod.modId() + ":" + kind.name().toLowerCase(Locale.ROOT) + ":" + id,
                kind, mod.modId(), mod.version(),
                mod.name() + " - " + kind.label() + " " + id,
                "Arquivo de dados: " + path, "{\"arquivo\":\"" + path + "\"}");
    }

    /** Adaptador: descobre capacidades olhando apenas nomes de pastas/arquivos. */
    public static ModInfo.Capability capabilityOf(String path) {
        String p = path.toLowerCase(Locale.ROOT);
        if (p.contains("/recipe")) return ModInfo.Capability.RECIPES;
        if (p.contains("/tags/")) return ModInfo.Capability.TAGS;
        if (p.contains("/structures/")) return ModInfo.Capability.STRUCTURES;
        if (p.contains("/worldgen/biome")) return ModInfo.Capability.BIOMES;
        if (p.contains("/dimension")) return ModInfo.Capability.DIMENSIONS;
        if (p.contains("/lang/")) return ModInfo.Capability.LANG;
        if (p.contains("/models/block") || p.contains("/blockstates")) return ModInfo.Capability.BLOCKS;
        if (p.contains("/models/item")) return ModInfo.Capability.ITEMS;
        return null;
    }

    /** Adaptador generico para mods desconhecidos: sem codigo especifico, so dados. */
    public static final class DataDrivenAdapter implements ModAdapter {
        @Override
        public String id() {
            return "neoforge-data";
        }

        @Override
        public int priority() {
            return -100;
        }

        @Override
        public boolean matches(ModInfo mod) {
            return !mod.jarPath().isBlank();
        }

        @Override
        public List<KnowledgeEntry> index(ModInfo mod, ModDataSource source) {
            return indexDataFiles(mod, source);
        }
    }
}
