package com.minecopilot.knowledge;

import java.util.EnumSet;
import java.util.Set;

/**
 * Descreve um mod instalado.
 *
 * @param modId      id do mod
 * @param name       nome exibivel
 * @param version    versao
 * @param authors    autores
 * @param description descricao
 * @param jarPath    caminho do jar (pode ser vazio)
 * @param capabilities capacidades detectadas por adaptadores
 */
public record ModInfo(String modId, String name, String version, String authors, String description,
                      String jarPath, Set<Capability> capabilities) {
    public ModInfo {
        modId = modId == null ? "" : modId;
        name = name == null || name.isBlank() ? modId : name;
        version = version == null ? "" : version;
        authors = authors == null ? "" : authors;
        description = description == null ? "" : description;
        jarPath = jarPath == null ? "" : jarPath;
        capabilities = capabilities == null ? EnumSet.noneOf(Capability.class)
                : EnumSet.copyOf(capabilities);
    }

    /** Capacidades genericas que qualquer mod pode ter. */
    public enum Capability {
        ITEMS, BLOCKS, ENTITIES, RECIPES, TAGS, BIOMES, STRUCTURES, ENERGY, MACHINES,
        LANG, CONFIG, DOCS, DIMENSIONS
    }
}
