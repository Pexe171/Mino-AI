package com.minecopilot;

import net.minecraft.resources.ResourceLocation;

/** Constantes e utilitarios compartilhados pelo mod. */
public final class MineCopilotConstants {
    public static final String MOD_ID = MineCopilot.MOD_ID;

    private MineCopilotConstants() {}

    public static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(MOD_ID, path);
    }
}
