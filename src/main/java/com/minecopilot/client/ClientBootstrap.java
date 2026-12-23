package com.minecopilot.client;

import com.minecopilot.MineCopilot;
import com.minecopilot.companion.MineIOCompanion;
import net.minecraft.client.Minecraft;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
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
        modEventBus.addListener((EntityRenderersEvent.RegisterLayerDefinitions event) ->
                event.registerLayerDefinition(MinoAIModel.LAYER_LOCATION, MinoAIModel::createBodyLayer));
        modEventBus.addListener((EntityRenderersEvent.RegisterRenderers event) ->
                event.registerEntityRenderer(MineIOCompanion.TYPE.get(), MineIORenderer::new));
        MineCopilot.LOGGER.debug("Cliente MineCopilot inicializado");
    }
}
