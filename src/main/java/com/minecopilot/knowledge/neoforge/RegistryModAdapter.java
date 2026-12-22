package com.minecopilot.knowledge.neoforge;

import com.minecopilot.knowledge.KnowledgeEntry;
import com.minecopilot.knowledge.KnowledgeKind;
import com.minecopilot.knowledge.ModInfo;
import com.minecopilot.knowledge.adapters.ModAdapter;
import com.minecopilot.knowledge.adapters.ModDataSource;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;

/**
 * Adaptador dos registros vivos do jogo (NeoForge).
 *
 * <p>Percorre os registries ja carregados pelo Minecraft/NeoForge e agrupa por
 * mod: itens, blocos, entidades e biomas. Isso cobre automaticamente qualquer
 * mod instalado, conhecido ou nao, sem integracao especifica.</p>
 */
public final class RegistryModAdapter implements ModAdapter {
    @Override
    public String id() {
        return "neoforge-registries";
    }

    @Override
    public int priority() {
        return 100;
    }

    @Override
    public boolean matches(ModInfo mod) {
        return true;
    }

    @Override
    public List<KnowledgeEntry> index(ModInfo mod, ModDataSource source) {
        List<KnowledgeEntry> out = new ArrayList<>();
        for (var item : BuiltInRegistries.ITEM) {
            ResourceLocation key = BuiltInRegistries.ITEM.getKey(item);
            if (!key.getNamespace().equals(mod.modId())) continue;
            String name = new ItemStack(item).getHoverName().getString();
            out.add(new KnowledgeEntry("item:" + key, KnowledgeKind.ITEM, mod.modId(), mod.version(),
                    name, "Item " + key + " — mod " + mod.name(), "{\"id\":\"" + key + "\"}"));
        }
        for (var block : BuiltInRegistries.BLOCK) {
            ResourceLocation key = BuiltInRegistries.BLOCK.getKey(block);
            if (!key.getNamespace().equals(mod.modId())) continue;
            out.add(new KnowledgeEntry("block:" + key, KnowledgeKind.BLOCK, mod.modId(), mod.version(),
                    block.getName().getString(), "Bloco " + key + " — mod " + mod.name(),
                    "{\"id\":\"" + key + "\"}"));
        }
        for (var entity : BuiltInRegistries.ENTITY_TYPE) {
            ResourceLocation key = BuiltInRegistries.ENTITY_TYPE.getKey(entity);
            if (!key.getNamespace().equals(mod.modId())) continue;
            out.add(new KnowledgeEntry("entity:" + key, KnowledgeKind.ENTITY, mod.modId(), mod.version(),
                    entity.getDescription().getString(), "Entidade " + key + " — mod " + mod.name(),
                    "{\"id\":\"" + key + "\"}"));
        }
        return out;
    }
}
