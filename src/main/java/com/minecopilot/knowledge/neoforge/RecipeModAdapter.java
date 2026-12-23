package com.minecopilot.knowledge.neoforge;

import com.minecopilot.MineCopilot;
import com.minecopilot.knowledge.KnowledgeEntry;
import com.minecopilot.knowledge.KnowledgeKind;
import com.minecopilot.knowledge.ModInfo;
import com.minecopilot.knowledge.adapters.ModAdapter;
import com.minecopilot.knowledge.adapters.ModDataSource;
import com.minecopilot.util.Json;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeHolder;

import java.util.ArrayList;
import java.util.List;

/**
 * Adaptador das receitas ja carregadas pelo servidor.
 *
 * <p>Indexa receitas reais de todos os mods (inclusive tipos customizados),
 * com resultado e ingredientes resolvidos. Roda na thread do servidor quando o
 * mundo termina de carregar.</p>
 */
public final class RecipeModAdapter implements ModAdapter {
    private final MinecraftServer server;

    public RecipeModAdapter(MinecraftServer server) {
        this.server = server;
    }

    @Override
    public String id() {
        return "neoforge-recipes";
    }

    @Override
    public int priority() {
        return 90;
    }

    @Override
    public boolean matches(ModInfo mod) {
        return true;
    }

    @Override
    public List<KnowledgeEntry> index(ModInfo mod, ModDataSource source) {
        List<KnowledgeEntry> out = new ArrayList<>();
        for (RecipeHolder<?> holder : server.getRecipeManager().getRecipes()) {
            String id = holder.id().toString();
            if (!id.startsWith(mod.modId() + ":")) continue;
            try {
                ItemStack result = holder.value().getResultItem(server.registryAccess());
                if (result.isEmpty()) continue;
                var recipe = com.minecopilot.game.GameLookup.recipeToJson(server, holder);
                out.add(new KnowledgeEntry("recipe:" + id, KnowledgeKind.RECIPE, mod.modId(), mod.version(),
                        "Receita de " + result.getHoverName().getString(),
                        "Receita " + id + " produz " + result.getCount() + "x "
                                + result.getHoverName().getString(),
                        Json.toJson(recipe)));
            } catch (RuntimeException error) {
                MineCopilot.LOGGER.warn("Receita {} ignorada durante a indexação ({})", id, error.getClass().getSimpleName());
            }
        }
        return out;
    }
}
