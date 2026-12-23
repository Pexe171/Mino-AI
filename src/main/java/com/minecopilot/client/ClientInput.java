package com.minecopilot.client;

import com.minecopilot.MineCopilot;
import com.minecopilot.net.EmergencyStopPayload;
import net.minecraft.client.Minecraft;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.network.PacketDistributor;

/** Registro e tratamento das teclas no cliente. */
@EventBusSubscriber(modid = MineCopilot.MOD_ID, value = Dist.CLIENT)
public final class ClientInput {
    private ClientInput() {}

    @SubscribeEvent
    public static void registerKeys(RegisterKeyMappingsEvent event) {
        event.register(KeyBindings.OPEN_CHAT);
        event.register(KeyBindings.PUSH_TO_TALK);
        event.register(KeyBindings.EMERGENCY_STOP);
    }

    @SubscribeEvent
    public static void onClientTick(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.getConnection() == null) ClientPayloadHandlers.setThinking(false);
        while (KeyBindings.OPEN_CHAT.consumeClick()) {
            if (mc.screen == null && mc.player != null) {
                mc.setScreen(new ChatScreen());
            }
        }
        while (KeyBindings.EMERGENCY_STOP.consumeClick()) {
            if (mc.getConnection() != null) {
                ClientPayloadHandlers.setThinking(false);
                PacketDistributor.sendToServer(new EmergencyStopPayload());
            }
        }
        VoiceInput.tick(mc);
    }
}
