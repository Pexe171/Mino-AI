package com.minecopilot.client;

import com.minecopilot.MineCopilot;
import com.minecopilot.companion.MineIOCompanion;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.resources.ResourceLocation;

final class MineIORenderer extends MobRenderer<MineIOCompanion, MinoAIModel<MineIOCompanion>> {
    private static final ResourceLocation TEXTURE = ResourceLocation.fromNamespaceAndPath(
            MineCopilot.MOD_ID, "textures/entity/mino_ai.png");

    MineIORenderer(EntityRendererProvider.Context context) {
        super(context, new MinoAIModel<>(context.bakeLayer(MinoAIModel.LAYER_LOCATION)), 0.4F);
    }

    @Override
    public ResourceLocation getTextureLocation(MineIOCompanion companion) {
        return TEXTURE;
    }
}
