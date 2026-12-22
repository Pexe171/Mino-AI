package com.minecopilot.client;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.KeyMapping;
import net.neoforged.neoforge.client.settings.KeyConflictContext;
import net.neoforged.neoforge.client.settings.KeyModifier;
import org.lwjgl.glfw.GLFW;

/** Teclas do mod, todas reconfiguraveis pelo jogador. */
public final class KeyBindings {
    public static final String CATEGORY = "key.categories.minecopilot";

    public static final KeyMapping OPEN_CHAT = new KeyMapping(
            "key.minecopilot.open_chat", KeyConflictContext.IN_GAME,
            InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_K, CATEGORY);

    public static final KeyMapping PUSH_TO_TALK = new KeyMapping(
            "key.minecopilot.push_to_talk", KeyConflictContext.IN_GAME,
            InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_V, CATEGORY);

    public static final KeyMapping EMERGENCY_STOP = new KeyMapping(
            "key.minecopilot.emergency_stop", KeyConflictContext.IN_GAME,
            InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_P, CATEGORY);

    private KeyBindings() {}
}
