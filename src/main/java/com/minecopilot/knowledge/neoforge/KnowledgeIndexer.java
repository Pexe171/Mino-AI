package com.minecopilot.knowledge.neoforge;

import com.minecopilot.MineCopilot;
import com.minecopilot.knowledge.KnowledgeEntry;
import com.minecopilot.knowledge.KnowledgeSearch;
import com.minecopilot.knowledge.ModIndexer;
import com.minecopilot.knowledge.ModInfo;
import com.minecopilot.knowledge.adapters.ModAdapter;
import com.minecopilot.knowledge.adapters.ModDataSource;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * Indexa o modpack inteiro em segundo plano.
 *
 * <p>Para cada mod: descobre metadados, escolhe o adaptador de maior prioridade
 * aplicavel e coleta entradas. Um mod com erro e registrado e ignorado, sem
 * cancelar os demais. Tudo roda em um executor de fundo.</p>
 */
public final class KnowledgeIndexer {
    private final KnowledgeSearch search;
    private final ModIndexer status;
    private final List<ModAdapter> adapters;
    private volatile List<ModInfo> mods = List.of();

    public KnowledgeIndexer(KnowledgeSearch search, ModIndexer status, List<ModAdapter> adapters) {
        this.search = search;
        this.status = status;
        this.adapters = List.copyOf(adapters);
    }

    public List<ModInfo> mods() {
        return mods;
    }

    /** Executa a indexacao completa. Chamar de um executor de fundo. */
    public void indexAll() {
        status.begin();
        try {
            List<ModInfo> installed = ModDiscovery.installedMods();
            this.mods = installed;
            int entries = 0;
            for (ModInfo mod : installed) {
                entries += indexMod(mod);
            }
            status.done(installed.size(), entries);
            MineCopilot.LOGGER.info("Indexacao concluida: {} mods, {} entradas", installed.size(), entries);
        } catch (Exception e) {
            status.fail(e.getMessage());
            MineCopilot.LOGGER.error("Falha na indexacao do modpack", e);
        }
    }

    private int indexMod(ModInfo mod) {
        List<ModAdapter> applicable = adapters.stream()
                .filter(a -> a.matches(mod))
                .sorted(Comparator.comparingInt(ModAdapter::priority).reversed())
                .toList();
        if (applicable.isEmpty()) return 0;

        ModDataSource source = ModDataSource.EMPTY;
        JarModDataSource jarSource = null;
        try {
            if (!mod.jarPath().isBlank() && java.nio.file.Files.isRegularFile(Path.of(mod.jarPath()))) {
                jarSource = new JarModDataSource(Path.of(mod.jarPath()));
                source = jarSource;
            }
            int count = 0;
            for (KnowledgeEntry entry : metadataEntries(mod)) {
                search.put(entry);
                count++;
            }
            for (ModAdapter adapter : applicable) {
                try {
                    List<KnowledgeEntry> entries = adapter.index(mod, source);
                    for (KnowledgeEntry entry : entries) {
                        search.put(entry);
                        count++;
                    }
                } catch (Exception e) {
                    MineCopilot.LOGGER.warn("Adaptador {} falhou no mod {}: {}",
                            adapter.id(), mod.modId(), e.getMessage());
                }
            }
            return count;
        } catch (Exception e) {
            MineCopilot.LOGGER.warn("Nao foi possivel abrir o jar de {}: {}", mod.modId(), e.getMessage());
            return 0;
        } finally {
            if (jarSource != null) {
                try {
                    jarSource.close();
                } catch (Exception ignored) {
                    // fechamento best-effort
                }
            }
        }
    }

    private static List<KnowledgeEntry> metadataEntries(ModInfo mod) {
        List<KnowledgeEntry> out = new ArrayList<>();
        out.add(new KnowledgeEntry("mod:" + mod.modId(), com.minecopilot.knowledge.KnowledgeKind.MOD_METADATA,
                mod.modId(), mod.version(), mod.name(),
                "Mod " + mod.name() + " (" + mod.modId() + ") versao " + mod.version()
                        + (mod.authors().isBlank() ? "" : " por " + mod.authors())
                        + ". " + mod.description(),
                "{\"capabilities\":\"" + mod.capabilities() + "\"}"));
        return out;
    }
}
