package com.minecopilot.client;

import com.minecopilot.MineCopilot;
import net.minecraft.client.Minecraft;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.neoforge.client.gui.ConfigurationScreen;
import net.neoforged.neoforge.client.gui.IConfigScreenFactory;

/**
 * Inicializacao exclusiva do cliente.
 *
 * <p>Chamada apenas quando {@code FMLEnvironment.dist.isClient()}. Mantem todas
 * as classes que tocam em UI/teclado/audio fora do caminho do servidor
 * dedicado, evitando {@code NoClassDefFoundError}.</p>
 */
public final class ClientBootstrap {
    private ClientBootstrap() {}

    public static void init(IEventBus modEventBus, ModContainer container) {
        container.registerExtensionPoint(IConfigScreenFactory.class, ConfigurationScreen::new);
        MineCopilot.LOGGER.debug("Cliente MineCopilot inicializado");
    }
}
