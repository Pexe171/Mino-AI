package com.minecopilot.security;

/** Niveis de permissao de uma ferramenta executavel pela IA. */
public enum PermissionLevel {
    /** Somente leitura de dados do jogador/mundo. */
    READ(0, "Leitura"),
    /** Sugere marcadores, anotacoes e calculos sem alterar o mundo. */
    SUGGEST(1, "Sugestao"),
    /** Altera o inventario do jogador ou o estado do agente. */
    ACT(2, "Acao"),
    /** Altera o mundo (quebrar/colocar blocos) e exige confirmacao. */
    WORLD_MODIFY(3, "Alterar mundo"),
    /** Irreversivel ou perigoso: sempre exige confirmacao explicita. */
    DANGEROUS(4, "Perigoso");

    private final int weight;
    private final String label;

    PermissionLevel(int weight, String label) {
        this.weight = weight;
        this.label = label;
    }

    public int weight() {
        return weight;
    }

    public String label() {
        return label;
    }

    public boolean requiresConfirmation() {
        return weight >= WORLD_MODIFY.weight;
    }

    public boolean atMost(PermissionLevel limit) {
        return weight <= limit.weight;
    }
}
