package com.minecopilot.knowledge;

/**
 * Tipo de conhecimento indexado.
 *
 * <p>Cada entrada guarda a origem ({@code source}) e a versao do mod de onde
 * veio, para nunca confundir informacoes de versoes diferentes.</p>
 */
public enum KnowledgeKind {
    MOD_METADATA("mod"),
    ITEM("item"),
    BLOCK("block"),
    ENTITY("entity"),
    BIOME("bioma"),
    RECIPE("receita"),
    TAG("tag"),
    STRUCTURE("estrutura"),
    CONFIG("configuracao"),
    TRANSLATION("traducao"),
    DOC("documentacao");

    private final String label;

    KnowledgeKind(String label) {
        this.label = label;
    }

    public String label() {
        return label;
    }
}
