package com.minecopilot.game;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.minecopilot.MineCopilot;
import com.mojang.serialization.JsonOps;
import com.minecopilot.util.Json;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeType;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Consultas reais de itens e receitas do servidor atual.
 *
 * <p>Usa o {@code RecipeManager} do servidor, portanto reflete exatamente o
 * modpack instalado, inclusive receitas de mods. Sempre na thread do servidor.</p>
 */
public final class GameLookup {
    private GameLookup() {}

    public static Optional<Item> itemById(String id) {
        ResourceLocation rl = ResourceLocation.tryParse(id);
        if (rl == null) return Optional.empty();
        return BuiltInRegistries.ITEM.getOptional(rl);
    }

    /** Item por id ou por nome exibivel (busca exata, depois contem). */
    public static Optional<Item> findItem(String query) {
        Optional<Item> byId = itemById(query);
        if (byId.isPresent()) return byId;
        String needle = query.toLowerCase(java.util.Locale.ROOT);
        List<Item> contains = new ArrayList<>();
        for (Item item : BuiltInRegistries.ITEM) {
            String name = new ItemStack(item).getHoverName().getString().toLowerCase(java.util.Locale.ROOT);
            if (name.equals(needle)) return Optional.of(item);
            if (name.contains(needle) && contains.size() < 8) contains.add(item);
        }
        return contains.isEmpty() ? Optional.empty() : Optional.of(contains.get(0));
    }

    /** Lista itens cujo id ou nome casa com a consulta. */
    public static List<Item> searchItems(String query, int limit) {
        String needle = query.toLowerCase(java.util.Locale.ROOT);
        List<Item> out = new ArrayList<>();
        for (Item item : BuiltInRegistries.ITEM) {
            String id = BuiltInRegistries.ITEM.getKey(item).toString();
            String name = new ItemStack(item).getHoverName().getString().toLowerCase(java.util.Locale.ROOT);
            if (id.contains(needle) || name.contains(needle)) {
                out.add(item);
                if (out.size() >= limit) break;
            }
        }
        return out;
    }

    public static String itemId(Item item) {
        return BuiltInRegistries.ITEM.getKey(item).toString();
    }

    public static String itemName(Item item) {
        return new ItemStack(item).getHoverName().getString();
    }

    /** Receitas cujo resultado e o item informado. */
    public static List<RecipeHolder<?>> recipesFor(MinecraftServer server, Item result) {
        List<RecipeHolder<?>> out = new ArrayList<>();
        ItemStack target = new ItemStack(result);
        for (RecipeHolder<?> holder : server.getRecipeManager().getRecipes()) {
            try {
                ItemStack output = holder.value().getResultItem(server.registryAccess());
                if (!output.isEmpty() && output.is(target.getItem())) out.add(holder);
            } catch (RuntimeException error) {
                MineCopilot.LOGGER.debug("Resultado de receita indisponível {}", holder.id(), error);
            }
        }
        return out;
    }

    /** Receitas em que o item aparece como ingrediente. */
    public static List<RecipeHolder<?>> recipesUsing(MinecraftServer server, Item ingredient) {
        List<RecipeHolder<?>> out = new ArrayList<>();
        for (RecipeHolder<?> holder : server.getRecipeManager().getRecipes()) {
            try {
                var recipe = holder.value();
                var inputs = recipe.getIngredients();
                boolean matches = inputs.stream().anyMatch(ing -> contains(ing, ingredient));
                if (!matches && inputs.isEmpty() && holder.id().getNamespace().equals("wandrous")) {
                    matches = inscribing(server, recipe).map(data -> data.get("on_slate"))
                            .flatMap(slate -> Ingredient.CODEC.parse(
                                    server.registryAccess().createSerializationContext(JsonOps.INSTANCE), slate).result())
                            .map(ing -> contains(ing, ingredient)).orElse(false);
                }
                if (matches) out.add(holder);
            } catch (RuntimeException error) {
                MineCopilot.LOGGER.debug("Ingredientes indisponíveis {}", holder.id(), error);
            }
        }
        return out;
    }

    private static boolean contains(Ingredient input, Item item) {
        if (input.isEmpty()) return false;
        for (ItemStack stack : input.getItems()) if (stack.is(item)) return true;
        return false;
    }

    private static Optional<JsonObject> inscribing(MinecraftServer server, Recipe<?> recipe) {
        var serializer = BuiltInRegistries.RECIPE_SERIALIZER.getKey(recipe.getSerializer());
        if (serializer == null || !"wandrous:arcane_inscribing".equals(serializer.toString())) return Optional.empty();
        var ops = server.registryAccess().createSerializationContext(JsonOps.INSTANCE);
        return Recipe.CODEC.encodeStart(ops, recipe).result().filter(e -> e.isJsonObject()).map(e -> e.getAsJsonObject());
    }

    /** Serializa uma receita para o modelo em formato compacto e legivel. */
    public static JsonObject recipeToJson(MinecraftServer server, RecipeHolder<?> holder) {
        Recipe<?> recipe = holder.value();
        JsonObject out = Json.object();
        out.addProperty("id", holder.id().toString());
        // Some custom recipes expose a transient RecipeType but a registered serializer.
        var type = recipe.getType();
        var typeId = type == null ? null : BuiltInRegistries.RECIPE_TYPE.getKey(type);
        if (typeId == null) {
            var serializer = recipe.getSerializer();
            typeId = serializer == null ? null : BuiltInRegistries.RECIPE_SERIALIZER.getKey(serializer);
            if (typeId != null) out.addProperty("origem_tipo", "serializador");
        }
        out.addProperty("tipo", typeId == null ? "desconhecido" : typeId.toString());
        ItemStack result = recipe.getResultItem(server.registryAccess());
        if (!result.isEmpty()) {
            JsonObject r = Json.object();
            r.addProperty("item", itemId(result.getItem()));
            r.addProperty("nome", result.getHoverName().getString());
            r.addProperty("quantidade", result.getCount());
            out.add("resultado", r);
        }
        JsonArray ingredients = new JsonArray();
        for (Ingredient ingredient : recipe.getIngredients()) {
            if (ingredient.isEmpty()) continue;
            ItemStack[] items = ingredient.getItems();
            JsonArray options = new JsonArray();
            int max = Math.min(items.length, 6);
            for (int i = 0; i < max; i++) {
                options.add(itemId(items[i].getItem()));
            }
            JsonObject ing = Json.object();
            ing.add("opcoes", options);
            ingredients.add(ing);
        }
        if (ingredients.isEmpty() && holder.id().getNamespace().equals("wandrous")) {
            inscribing(server, recipe).ifPresent(raw -> {
                var details = Json.object();
                for (String field : List.of("glyphs","on_slate","tier","ticks")) {
                    if (raw.has(field)) details.add(field, raw.get(field));
                }
                out.add("inscricao", details);
            });
        }
        if (ingredients.isEmpty() && !out.has("inscricao")) out.addProperty("ingredientes_disponiveis", false);
        out.add("ingredientes", ingredients);
        return out;
    }

    /** Tipos de receita registrados (para descoberta de sistemas de mods). */
    public static List<String> recipeTypes() {
        List<String> out = new ArrayList<>();
        for (RecipeType<?> type : BuiltInRegistries.RECIPE_TYPE) {
            ResourceLocation key = BuiltInRegistries.RECIPE_TYPE.getKey(type);
            if (key != null) out.add(key.toString());
        }
        out.sort(String::compareTo);
        return out;
    }
}
