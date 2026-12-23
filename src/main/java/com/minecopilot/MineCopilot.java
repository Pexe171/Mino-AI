package com.minecopilot;

import com.minecopilot.companion.MineIOCompanion;
import com.minecopilot.config.AiConfig;
import com.minecopilot.config.GeneralConfig;
import com.minecopilot.config.VoiceConfig;
import com.minecopilot.net.CopilotNetwork;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.neoforge.common.NeoForge;
import org.slf4j.Logger;
import com.mojang.logging.LogUtils;

/**
 * Ponto de entrada do MineCopilot AI.
 *
 * <p>Carrega em client e server. Toda a UI, teclado e audio ficam em classes
 * exclusivas do client, carregadas apenas quando {@code FMLEnvironment.dist}
 * for {@code Dist.CLIENT}.</p>
 */
@Mod(MineCopilot.MOD_ID)
public final class MineCopilot {
    public static final String MOD_ID = "minecopilot";
    public static final Logger LOGGER = LogUtils.getLogger();

    public MineCopilot(IEventBus modEventBus, ModContainer modContainer) {
        LOGGER.info("Iniciando MineCopilot AI");

        modContainer.registerConfig(ModConfig.Type.COMMON, GeneralConfig.SPEC, "minecopilot-general.toml");
        modContainer.registerConfig(ModConfig.Type.COMMON, AiConfig.SPEC, "minecopilot-ai.toml");
        modContainer.registerConfig(ModConfig.Type.CLIENT, VoiceConfig.SPEC, "minecopilot-voice.toml");

        modEventBus.addListener(CopilotNetwork::register);
        MineIOCompanion.register(modEventBus);
        NeoForge.EVENT_BUS.register(new ServerLifecycle());

        if (net.neoforged.fml.loading.FMLEnvironment.dist.isClient()) {
            com.minecopilot.client.ClientBootstrap.init(modEventBus, modContainer);
        }
    }
}
