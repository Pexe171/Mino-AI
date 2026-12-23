package com.minecopilot.client;

import com.minecopilot.net.ProviderConfigPayload;
import com.minecopilot.net.ProviderStatusRequestPayload;
import com.minecopilot.net.ProviderTestRequestPayload;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import net.minecraft.util.FormattedCharSequence;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.ArrayList;
import java.util.List;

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
    private static final int PADDING = 10;
    private static final int FIELD_HEIGHT = 18;
    private static final int LABEL_HEIGHT = 10;
    private static final int GAP = 6;
    private static final int ACCENT = 0xFF5AC8FA;

    private EditField providerBox;
    private EditField keyBox;
    private EditField endpointBox;
    private EditField modelBox;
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
        panelWidth = Math.min(this.width - 20, 460);
        int contentWidth = panelWidth - PADDING * 2;
        // Cabecalho (titulo + dica) + 4 campos + botoes + status.
        panelHeight = PADDING + 32 + blockHeight() * 4 + FIELD_HEIGHT + 20 + PADDING;
        panelTop = Math.max(PADDING, (this.height - panelHeight) / 2);
        panelLeft = (this.width - panelWidth) / 2;

        int fieldLeft = panelLeft + PADDING;
        int y = panelTop + PADDING + 32;

        providerBox = field(fieldLeft, y, contentWidth,
                "cosmospro, openai, gemini, anthropic, openai_compatible");
        y += blockHeight();
        keyBox = field(fieldLeft, y, contentWidth,
                "API Key (deixe vazio para manter a atual)");
        // A chave nunca aparece na tela: apenas asteriscos do tamanho do texto.
        keyBox.box.setFormatter((text, offset) -> FormattedCharSequence.forward(
                "*".repeat(text.length()), Style.EMPTY));
        y += blockHeight();
        endpointBox = field(fieldLeft, y, contentWidth, "Endpoint (vazio = manter o atual)");
        y += blockHeight();
        modelBox = field(fieldLeft, y, contentWidth, "Modelo (vazio = manter o atual)");
        y += blockHeight();

        int[] widths = split(contentWidth, 80, 110, 80);
        int x = fieldLeft;
        addRenderableWidget(new FlatButton(x, y, widths[0], FIELD_HEIGHT,
                Component.translatable("minecopilot.config.save"), b -> save(), ACCENT));
        x += widths[0] + GAP;
        addRenderableWidget(new FlatButton(x, y, widths[1], FIELD_HEIGHT,
                Component.translatable("minecopilot.config.test"), b -> test(), ACCENT));
        x += widths[1] + GAP;
        addRenderableWidget(new FlatButton(x, y, widths[2], FIELD_HEIGHT,
                Component.translatable("minecopilot.config.back"), b -> onClose(), 0xFFB0B0B0));

        setInitialFocus(providerBox.box);
        ClientPayloadHandlers.ProviderStatus last = ClientPayloadHandlers.lastProviderStatus();
        if (last != null) {
            applyStatus(last);
        } else {
            providerBox.box.setValue(com.minecopilot.config.AiConfig.defaultProvider());
            keyBox.box.setHint(Component.translatable("minecopilot.config.key_missing"));
        }
        PacketDistributor.sendToServer(new ProviderStatusRequestPayload());
    }

    private EditField field(int x, int y, int width, String hint) {
        EditBox box = new EditBox(this.font, x, y, width, FIELD_HEIGHT, Component.literal(hint));
        box.setMaxLength(4096);
        box.setHint(Component.literal(hint));
        addRenderableWidget(box);
        return new EditField(box, hint);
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
        if (!status.providerId().isBlank()) providerBox.box.setValue(status.providerId());
        endpointBox.box.setValue(status.endpoint() == null ? "" : status.endpoint());
        modelBox.box.setValue(status.model() == null ? "" : status.model());
        keyBox.box.setValue("");
        keyBox.box.setHint(status.hasKey()
                ? Component.translatable("minecopilot.config.key_keep", status.maskedKey())
                : Component.translatable("minecopilot.config.key_missing"));
        setStatus(status.hasKey() ? "Chave atual: " + status.maskedKey() : "Sem chave configurada",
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
        String providerId = providerBox.box.getValue().trim().toLowerCase(java.util.Locale.ROOT);
        String key = keyBox.box.getValue();
        String endpoint = endpointBox.box.getValue().trim();
        String model = modelBox.box.getValue().trim();
        if (providerId.isEmpty()) {
            setStatus("Informe o provedor.", true);
            return;
        }
        if (key.isEmpty() && endpoint.isEmpty() && model.isEmpty()) {
            setStatus("Nada para salvar: informe a chave, o endpoint ou o modelo.", true);
            return;
        }
        PacketDistributor.sendToServer(new ProviderConfigPayload(providerId, key, endpoint, model));
        keyBox.box.setValue("");
        setStatus("Enviando ao servidor...", false);
    }

    private void test() {
        String providerId = providerBox.box.getValue().trim().toLowerCase(java.util.Locale.ROOT);
        PacketDistributor.sendToServer(new ProviderTestRequestPayload(providerId));
        setStatus("Testando conexao...", false);
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        // Mesmo criterio do chat: mundo visivel, sem desfoque.
        graphics.fillGradient(0, 0, this.width, this.height, 0x40101010, 0x80101010);
        graphics.fill(panelLeft, panelTop, panelLeft + panelWidth, panelTop + panelHeight, 0xD0101010);
        graphics.renderOutline(panelLeft, panelTop, panelWidth, panelHeight, 0x30FFFFFF);
        graphics.drawString(this.font, this.title, panelLeft + PADDING, panelTop + PADDING, 0xFFFFFF);
        graphics.drawString(this.font, Component.translatable("minecopilot.config.hint_key"),
                panelLeft + PADDING, panelTop + PADDING + 11, 0x9FE0A0);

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

    private void label(GuiGraphics graphics, Component text, EditField field) {
        graphics.drawString(this.font, text, field.box.getX(), field.box.getY() - 10, 0xAAAAAA);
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

    /** Campo de texto com a dica usada quando o valor esta vazio. */
    private record EditField(EditBox box, String hint) {}
}
