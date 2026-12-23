package com.minecopilot.client;

import com.minecopilot.net.ProviderConfigPayload;
import com.minecopilot.net.ProviderStatusRequestPayload;
import com.minecopilot.net.ProviderTestRequestPayload;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import net.minecraft.util.FormattedCharSequence;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * Configuracao do provedor dentro do jogo: provedor ativo, chave, endpoint e
 * modelo.
 *
 * <p>A chave e digitada aqui e enviada ao servidor, que a grava no cofre local
 * (nunca em log, chat ou arquivo do mod). O campo da chave e sempre exibido
 * mascarado; o valor nunca volta do servidor. Endpoint e modelo sao opcionais:
 * deixar em branco mantem o que ja esta configurado.</p>
 */
public final class ProviderConfigScreen extends Screen {
    private static final int PADDING = 8;
    private static final int FIELD_HEIGHT = 20;
    private static final int LABEL_HEIGHT = 11;
    private static final int GAP = 6;

    private EditBox providerBox;
    private EditBox keyBox;
    private EditBox endpointBox;
    private EditBox modelBox;
    private String statusLine = "";
    private boolean statusIsError;
    private int panelLeft;
    private int panelTop;
    private int panelWidth;
    private int panelHeight;

    public ProviderConfigScreen() {
        super(Component.translatable("minecopilot.config.title"));
    }

    private int blockHeight() {
        return LABEL_HEIGHT + FIELD_HEIGHT + GAP;
    }

    @Override
    protected void init() {
        panelWidth = Math.min(this.width - 20, 440);
        int contentWidth = panelWidth - PADDING * 2;
        // Cabecalho (2 linhas) + 4 campos + botoes + status.
        panelHeight = PADDING + 24 + blockHeight() * 4 + BUTTON_HEIGHT() + 20 + PADDING;
        panelTop = Math.max(PADDING, (this.height - panelHeight) / 2);
        panelLeft = (this.width - panelWidth) / 2;

        int fieldLeft = panelLeft + PADDING;
        int y = panelTop + PADDING + 24;

        providerBox = field(fieldLeft, y, contentWidth,
                "cosmospro, openai, gemini, anthropic, openai_compatible");
        y += blockHeight();
        keyBox = field(fieldLeft, y, contentWidth,
                "API Key (deixe vazio para manter a atual)");
        // A chave nunca aparece na tela: apenas asteriscos do tamanho do texto.
        keyBox.setFormatter((text, offset) -> FormattedCharSequence.forward(
                "*".repeat(text.length()), Style.EMPTY));
        y += blockHeight();
        endpointBox = field(fieldLeft, y, contentWidth, "Endpoint (vazio = manter o atual)");
        y += blockHeight();
        modelBox = field(fieldLeft, y, contentWidth, "Modelo (vazio = manter o atual)");
        y += blockHeight();

        int[] widths = split(contentWidth, 80, 110, 80);
        int x = fieldLeft;
        addRenderableWidget(Button.builder(Component.translatable("minecopilot.config.save"), b -> save())
                .bounds(x, y, widths[0], FIELD_HEIGHT).build());
        x += widths[0] + GAP;
        addRenderableWidget(Button.builder(Component.translatable("minecopilot.config.test"), b -> test())
                .bounds(x, y, widths[1], FIELD_HEIGHT).build());
        x += widths[1] + GAP;
        addRenderableWidget(Button.builder(Component.translatable("minecopilot.config.back"), b -> onClose())
                .bounds(x, y, widths[2], FIELD_HEIGHT).build());

        setInitialFocus(providerBox);
        ClientPayloadHandlers.ProviderStatus last = ClientPayloadHandlers.lastProviderStatus();
        if (last != null) {
            applyStatus(last);
        } else {
            providerBox.setValue(com.minecopilot.config.AiConfig.defaultProvider());
            keyBox.setHint(Component.translatable("minecopilot.config.key_missing"));
        }
        PacketDistributor.sendToServer(new ProviderStatusRequestPayload());
    }

    private static int BUTTON_HEIGHT() {
        return FIELD_HEIGHT;
    }

    private EditBox field(int x, int y, int width, String hint) {
        EditBox box = new EditBox(this.font, x, y, width, FIELD_HEIGHT, Component.literal(hint));
        box.setMaxLength(4096);
        box.setHint(Component.literal(hint));
        addRenderableWidget(box);
        return box;
    }

    /** Divide a largura disponivel entre os botoes (nunca sai do painel). */
    private static int[] split(int available, int... desired) {
        int gaps = GAP * (desired.length - 1);
        int usable = Math.max(desired.length * 20, available - gaps);
        int total = 0;
        for (int value : desired) total += value;
        int[] out = new int[desired.length];
        int used = 0;
        for (int i = 0; i < desired.length; i++) {
            if (i == desired.length - 1) {
                out[i] = Math.max(20, usable - used);
            } else {
                out[i] = Math.max(20, (int) ((long) usable * desired[i] / total));
                used += out[i];
            }
        }
        return out;
    }

    /** O servidor respondeu com o estado real do provedor. */
    void applyStatus(ClientPayloadHandlers.ProviderStatus status) {
        if (status == null || providerBox == null) return;
        if (!status.providerId().isBlank()) providerBox.setValue(status.providerId());
        endpointBox.setValue(status.endpoint() == null ? "" : status.endpoint());
        modelBox.setValue(status.model() == null ? "" : status.model());
        keyBox.setValue("");
        keyBox.setHint(status.hasKey()
                ? Component.translatable("minecopilot.config.key_keep", status.maskedKey())
                : Component.translatable("minecopilot.config.key_missing"));
        setStatus((status.hasKey() ? "Chave atual: " + status.maskedKey() : "Sem chave configurada"),
                !status.hasKey());
    }

    private void setStatus(String text, boolean error) {
        statusLine = text == null ? "" : text;
        statusIsError = error;
    }

    /**
     * Envia os campos ao servidor.
     *
     * <p>A chave sai do campo imediatamente apos o envio, para reduzir o tempo
     * em que fica em memoria no cliente.</p>
     */
    private void save() {
        String providerId = providerBox.getValue().trim().toLowerCase(java.util.Locale.ROOT);
        String key = keyBox.getValue();
        String endpoint = endpointBox.getValue().trim();
        String model = modelBox.getValue().trim();
        if (providerId.isEmpty()) {
            setStatus("Informe o provedor.", true);
            return;
        }
        if (key.isEmpty() && endpoint.isEmpty() && model.isEmpty()) {
            setStatus("Nada para salvar: informe a chave, o endpoint ou o modelo.", true);
            return;
        }
        PacketDistributor.sendToServer(new ProviderConfigPayload(providerId, key, endpoint, model));
        keyBox.setValue("");
        setStatus("Enviando ao servidor...", false);
    }

    private void test() {
        String providerId = providerBox.getValue().trim().toLowerCase(java.util.Locale.ROOT);
        PacketDistributor.sendToServer(new ProviderTestRequestPayload(providerId));
        setStatus("Testando conexao...", false);
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        // Mesmo criterio do chat: mundo visivel, sem desfoque.
        graphics.fillGradient(0, 0, this.width, this.height, 0x40101010, 0x80101010);
        graphics.fill(panelLeft, panelTop, panelLeft + panelWidth, panelTop + panelHeight, 0xC0101010);
        graphics.drawString(this.font, this.title, panelLeft + PADDING, panelTop + PADDING, 0xFFFFFF);
        graphics.drawString(this.font, Component.translatable("minecopilot.config.hint_key"),
                panelLeft + PADDING, panelTop + PADDING + 12, 0x9FE0A0);

        label(graphics, Component.translatable("minecopilot.config.provider"), providerBox);
        label(graphics, Component.translatable("minecopilot.config.key"), keyBox);
        label(graphics, Component.translatable("minecopilot.config.endpoint"), endpointBox);
        label(graphics, Component.translatable("minecopilot.config.model"), modelBox);

        if (!statusLine.isEmpty()) {
            int color = statusIsError ? 0xFF7070 : 0xFFD080;
            graphics.drawString(this.font, statusLine, panelLeft + PADDING,
                    panelTop + panelHeight - PADDING - LABEL_HEIGHT, color);
        }
        super.render(graphics, mouseX, mouseY, partialTick);
    }

    private void label(GuiGraphics graphics, Component text, EditBox box) {
        graphics.drawString(this.font, text, box.getX(), box.getY() - 10, 0xAAAAAA);
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (keyCode == 257) { // Enter em qualquer campo salva, como nos formularios do jogo
            save();
            return true;
        }
        if (keyCode == 256) { // Esc
            onClose();
            return true;
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    @Override
    public boolean isPauseScreen() {
        return !com.minecopilot.config.GeneralConfig.keepGameRunning();
    }

    /** Mesmo motivo do chat: super.render() nao pode redesenhar o desfoque por cima. */
    @Override
    public void renderBackground(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        // intencionalmente vazio
    }
}
