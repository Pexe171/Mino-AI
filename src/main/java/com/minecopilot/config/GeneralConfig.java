package com.minecopilot.config;

import net.neoforged.neoforge.common.ModConfigSpec;

/** Configuracao geral, de interface e de conhecimento (lado comum). */
public final class GeneralConfig {
    public static final ModConfigSpec SPEC;

    private static final ModConfigSpec.BooleanValue SHARE_HEALTH;
    private static final ModConfigSpec.BooleanValue SHARE_HUNGER;
    private static final ModConfigSpec.BooleanValue SHARE_EXPERIENCE;
    private static final ModConfigSpec.BooleanValue SHARE_POSITION;
    private static final ModConfigSpec.BooleanValue SHARE_BIOME;
    private static final ModConfigSpec.BooleanValue SHARE_INVENTORY;
    private static final ModConfigSpec.BooleanValue SHARE_LOOKED_AT;
    private static final ModConfigSpec.BooleanValue SHARE_NEARBY_ENTITIES;

    private static final ModConfigSpec.BooleanValue INDEX_MODS;
    private static final ModConfigSpec.BooleanValue INDEX_RECIPES;
    private static final ModConfigSpec.BooleanValue INDEX_LANG;
    private static final ModConfigSpec.BooleanValue READ_MOD_CONFIGS;
    private static final ModConfigSpec.BooleanValue ALLOW_WEB_SEARCH;

    private static final ModConfigSpec.BooleanValue KEEP_GAME_RUNNING;
    private static final ModConfigSpec.BooleanValue SHOW_TOOL_ACTIONS;
    private static final ModConfigSpec.IntValue CHAT_HISTORY_DISPLAY;
    private static final ModConfigSpec.IntValue BUBBLE_MAX_LINES;

    private static final ModConfigSpec.BooleanValue AUTONOMY_ENABLED;
    private static final ModConfigSpec.BooleanValue REQUIRE_CONFIRMATION;
    private static final ModConfigSpec.IntValue AUTONOMY_MAX_RADIUS;
    private static final ModConfigSpec.BooleanValue ALLOW_MINER_BREAK;

    static {
        ModConfigSpec.Builder builder = new ModConfigSpec.Builder();

        builder.comment("Que informacoes do jogador podem ser enviadas ao provedor de IA")
                .push("privacy");
        SHARE_HEALTH = builder.define("shareHealth", true);
        SHARE_HUNGER = builder.define("shareHunger", true);
        SHARE_EXPERIENCE = builder.define("shareExperience", true);
        SHARE_POSITION = builder.define("sharePosition", true);
        SHARE_BIOME = builder.define("shareBiome", true);
        SHARE_INVENTORY = builder.define("shareInventory", false);
        SHARE_LOOKED_AT = builder.define("shareLookedAtBlock", true);
        SHARE_NEARBY_ENTITIES = builder.define("shareNearbyEntities", false);
        builder.pop();

        builder.comment("Indexacao do modpack").push("knowledge");
        INDEX_MODS = builder.define("indexInstalledMods", true);
        INDEX_RECIPES = builder.define("indexRecipes", true);
        INDEX_LANG = builder.define("indexTranslations", true);
        READ_MOD_CONFIGS = builder.comment("Le (somente leitura) arquivos de configuracao TOML dos mods")
                .define("readModConfigs", true);
        ALLOW_WEB_SEARCH = builder.comment("Permite pesquisa externa quando configurada")
                .define("allowWebSearch", false);
        builder.pop();

        builder.comment("Interface").push("ui");
        KEEP_GAME_RUNNING = builder.comment("Nao pausa o jogo enquanto o chat esta aberto")
                .define("keepGameRunning", true);
        SHOW_TOOL_ACTIONS = builder.define("showToolActions", true);
        CHAT_HISTORY_DISPLAY = builder.defineInRange("historyDisplayLimit", 200, 20, 5000);
        BUBBLE_MAX_LINES = builder.defineInRange("messageMaxLines", 12, 2, 100);
        builder.pop();

        builder.comment("Agente autonomo").push("autonomy");
        AUTONOMY_ENABLED = builder.comment("Permite que o agente execute objetivos autonomos")
                .define("enabled", true);
        REQUIRE_CONFIRMATION = builder.comment("Pede confirmacao antes de acoes irreversiveis")
                .define("requireConfirmation", true);
        AUTONOMY_MAX_RADIUS = builder.comment("Raio maximo de exploracao autonoma em blocos")
                .defineInRange("maxRadius", 128, 8, 4096);
        ALLOW_MINER_BREAK = builder.comment("Permite mineracao autonoma (apenas blocos seguros)")
                .define("allowMining", false);
        builder.pop();

        SPEC = builder.build();
    }

    private GeneralConfig() {}

    public static boolean shareHealth() { return SHARE_HEALTH.get(); }
    public static boolean shareHunger() { return SHARE_HUNGER.get(); }
    public static boolean shareExperience() { return SHARE_EXPERIENCE.get(); }
    public static boolean sharePosition() { return SHARE_POSITION.get(); }
    public static boolean shareBiome() { return SHARE_BIOME.get(); }
    public static boolean shareInventory() { return SHARE_INVENTORY.get(); }
    public static boolean shareLookedAt() { return SHARE_LOOKED_AT.get(); }
    public static boolean shareNearbyEntities() { return SHARE_NEARBY_ENTITIES.get(); }

    public static boolean indexMods() { return INDEX_MODS.get(); }
    public static boolean indexRecipes() { return INDEX_RECIPES.get(); }
    public static boolean indexLang() { return INDEX_LANG.get(); }
    public static boolean readModConfigs() { return READ_MOD_CONFIGS.get(); }
    public static boolean allowWebSearch() { return ALLOW_WEB_SEARCH.get(); }

    public static boolean keepGameRunning() { return KEEP_GAME_RUNNING.get(); }
    public static boolean showToolActions() { return SHOW_TOOL_ACTIONS.get(); }
    public static int chatHistoryDisplay() { return CHAT_HISTORY_DISPLAY.get(); }
    public static int bubbleMaxLines() { return BUBBLE_MAX_LINES.get(); }

    public static boolean autonomyEnabled() { return AUTONOMY_ENABLED.get(); }
    public static boolean requireConfirmation() { return REQUIRE_CONFIRMATION.get(); }
    public static int autonomyMaxRadius() { return AUTONOMY_MAX_RADIUS.get(); }
    public static boolean allowMining() { return ALLOW_MINER_BREAK.get(); }
}
