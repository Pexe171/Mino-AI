package com.minecopilot.knowledge.adapters;

import com.minecopilot.knowledge.KnowledgeEntry;
import com.minecopilot.knowledge.ModInfo;

import java.util.List;

/**
 * Adaptador de conhecimento para mods.
 *
 * <p>O {@code GenericAdapter} sempre pode indexar o que e generico (registros,
 * receitas, traducoes). Adaptadores especificos declaram maior prioridade e
 * detalham sistemas proprios (energia, maquinas, guias) sem que o nucleo
 * dependa deles: se um mod nao tiver adaptador, nada quebra.</p>
 */
public interface ModAdapter {
    /** Id estavel do adaptador. */
    String id();

    /** Prioridade: maior vence quando varios adaptadores casam. */
    default int priority() {
        return 0;
    }

    /** Se este adaptador sabe lidar com o mod informado. */
    boolean matches(ModInfo mod);

    /**
     * Indexa conhecimento adicional.
     *
     * @param source acesso controlado aos dados do mod (nunca executa codigo)
     */
    List<KnowledgeEntry> index(ModInfo mod, ModDataSource source);
}
