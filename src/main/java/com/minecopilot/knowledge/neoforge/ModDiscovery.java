package com.minecopilot.knowledge.neoforge;

import com.minecopilot.MineCopilot;
import com.minecopilot.knowledge.KnowledgeEntry;
import com.minecopilot.knowledge.ModInfo;
import com.minecopilot.knowledge.adapters.GenericModAdapter;
import com.minecopilot.knowledge.adapters.ModAdapter;
import net.neoforged.fml.ModList;
import net.neoforged.neoforgespi.language.IModInfo;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;

/** Descobre os mods instalados usando a API do NeoForge (sem abrir jars arbitrarios). */
public final class ModDiscovery {
    private ModDiscovery() {}

    public static List<ModInfo> installedMods() {
        List<ModInfo> out = new ArrayList<>();
        ModList list = ModList.get();
        if (list == null) return out;
        for (IModInfo info : list.getMods()) {
            out.add(toModInfo(info));
        }
        out.sort(java.util.Comparator.comparing(ModInfo::modId));
        return out;
    }

    private static ModInfo toModInfo(IModInfo info) {
        String jarPath = "";
        try {
            var file = info.getOwningFile().getFile();
            if (file != null) {
                Path path = file.getFilePath();
                if (path != null) jarPath = path.toString();
            }
        } catch (RuntimeException e) {
            // Mods de dev/local podem nao ter caminho fisico.
            MineCopilot.LOGGER.debug("Sem caminho de jar para {}", info.getModId());
        }
        String description = info.getDescription() == null ? "" : info.getDescription();
        String authors = String.valueOf(info.getConfig().getConfigElement("authors").orElse(""));
        Set<ModInfo.Capability> capabilities = EnumSet.noneOf(ModInfo.Capability.class);
        capabilities.add(ModInfo.Capability.LANG);
        if (!jarPath.isBlank()) capabilities.add(ModInfo.Capability.CONFIG);
        return new ModInfo(info.getModId(), info.getDisplayName(), info.getVersion().toString(),
                authors, description, jarPath, capabilities);
    }

    /** Adaptadores padrao sempre disponiveis (ordem nao importa: a prioridade decide). */
    public static List<ModAdapter> defaultAdapters() {
        List<ModAdapter> adapters = new ArrayList<>();
        adapters.add(new RegistryModAdapter());
        adapters.add(new JarModDataSource.DataDrivenAdapter());
        adapters.add(new GenericModAdapter());
        return adapters;
    }
}
