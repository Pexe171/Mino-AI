package com.minecopilot.knowledge;

/**
 * Uma unidade de conhecimento sobre o modpack.
 *
 * @param id       identificador estavel, ex.: {@code minecraft:iron_sword}
 * @param kind     tipo da entrada
 * @param modId    mod de origem (ou "minecraft")
 * @param modVersion versao do mod no momento da indexacao
 * @param title    titulo legivel
 * @param text     texto pesquisavel (nome localizado, descricao, receita...)
 * @param dataJson dados estruturados opcionais (JSON)
 */
public record KnowledgeEntry(String id, KnowledgeKind kind, String modId, String modVersion,
                             String title, String text, String dataJson) {
    public KnowledgeEntry {
        id = id == null ? "" : id;
        modId = modId == null ? "minecraft" : modId;
        modVersion = modVersion == null ? "" : modVersion;
        title = title == null ? "" : title;
        text = text == null ? "" : text;
        dataJson = dataJson == null ? "" : dataJson;
    }

    /** Texto completo usado na indexacao textual. */
    public String searchableText() {
        return title + " " + text + " " + id;
    }
}
