package com.minecopilot.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Button;
import net.minecraft.network.chat.Component;

/**
 * Botao achatado no estilo do painel do MineCopilot.
 *
 * <p>Substitui a textura cinza padrao do Minecraft por um fundo escuro com
 * borda de destaque (visivel ao passar o mouse) e texto centralizado, para as
 * telas do mod combinarem entre si. O texto rola em vez de vazar do botao
 * quando nao cabe.</p>
 */
class FlatButton extends Button {
    private final int accent;

    FlatButton(int x, int y, int width, int height, Component message, OnPress onPress, int accent) {
        super(x, y, width, height, message, onPress, DEFAULT_NARRATION);
        this.accent = accent;
    }

    @Override
    protected void renderWidget(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        boolean hover = isHoveredOrFocused() && active;
        int background = !active ? 0x80101010
                : hover ? 0xE0242C3A
                : 0xC0181C26;
        graphics.fill(getX(), getY(), getX() + getWidth(), getY() + getHeight(), background);
        graphics.renderOutline(getX(), getY(), getWidth(), getHeight(),
                !active ? 0x30FFFFFF : hover ? accent : 0x50FFFFFF);
        int textColor = !active ? 0x707070 : hover ? 0xFFFFFF : 0xC8C8C8;
        AbstractWidget.renderScrollingString(graphics, Minecraft.getInstance().font, getMessage(),
                getX() + 4, getY() + (getHeight() - 8) / 2, getX() + getWidth() - 4,
                getY() + getHeight(), textColor);
    }
}
