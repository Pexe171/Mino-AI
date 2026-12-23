package com.minecopilot.client;

import com.minecopilot.net.AskPayload;
import com.minecopilot.net.ClearHistoryPayload;
import com.minecopilot.net.EmergencyStopPayload;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.List;

/**
 * Tela principal do MineCopilot.
 *
 * <p>Segue o estilo do Minecraft: painel escuro translucido, fonte do jogo,
 * sem bloquear o mundo quando {@code keepGameRunning} esta ativo. A conversa
 * e a resposta chegam por pacotes do servidor, nunca por chamada direta de IA
 * no cliente.</p>
 */
public final class ChatScreen extends Screen {
    private static final int PADDING = 8;
    private static final int INPUT_HEIGHT = 20;
    private static final int BUTTON_HEIGHT = 20;
    private static final int ROW_GAP = 4;

    private EditBox input;
    private int scroll;
    private Button approveButton;
    private Button denyButton;
    private int controlsTop;

    public ChatScreen() {
        super(Component.translatable("minecopilot.chat.title"));
    }

    @Override
    protected void init() {
        int panelWidth = Math.min(this.width - 40, 520);
        int left = (this.width - panelWidth) / 2;
        int innerLeft = left + PADDING;
        int innerWidth = panelWidth - PADDING * 2;

        // Duas linhas de botoes (confirmação e agente) ocupam o rodape.
        int controlsHeight = BUTTON_HEIGHT * 2 + ROW_GAP;
        int inputY = this.height - PADDING - INPUT_HEIGHT - controlsHeight - 6;
        controlsTop = inputY + INPUT_HEIGHT + 6;

        input = new EditBox(this.font, innerLeft, inputY, innerWidth - 70, INPUT_HEIGHT,
                Component.translatable("minecopilot.chat.placeholder"));
        input.setMaxLength(4000);
        input.setHint(Component.translatable("minecopilot.chat.placeholder"));
        addRenderableWidget(input);

        addRenderableWidget(Button.builder(Component.translatable("minecopilot.chat.send"), b -> send())
                .bounds(left + panelWidth - PADDING - 64, inputY, 64, INPUT_HEIGHT)
                .build());

        // Linha 1: limpar historico e a confirmacao Sim/Nao.
        int[] widths = split(innerWidth, 100, 60, 60);
        int x = innerLeft;
        addRenderableWidget(Button.builder(Component.translatable("minecopilot.chat.clear"),
                        b -> clearHistory())
                .bounds(x, controlsTop, widths[0], BUTTON_HEIGHT).build());
        x += widths[0] + ROW_GAP;
        approveButton = addRenderableWidget(Button.builder(Component.translatable("minecopilot.chat.approve"),
                        b -> ClientPayloadHandlers.answerConfirmation(true))
                .bounds(x, controlsTop, widths[1], BUTTON_HEIGHT).build());
        x += widths[1] + ROW_GAP;
        denyButton = addRenderableWidget(Button.builder(Component.translatable("minecopilot.chat.deny"),
                        b -> ClientPayloadHandlers.answerConfirmation(false))
                .bounds(x, controlsTop, widths[2], BUTTON_HEIGHT).build());

        // Linha 2: parar o agente e abrir a configuracao do provedor.
        int secondRow = controlsTop + BUTTON_HEIGHT + ROW_GAP;
        int half = (innerWidth - ROW_GAP) / 2;
        addRenderableWidget(Button.builder(Component.translatable("minecopilot.chat.stop_agent"),
                        b -> stopAgent())
                .bounds(innerLeft, secondRow, half, BUTTON_HEIGHT).build());
        addRenderableWidget(Button.builder(Component.translatable("minecopilot.chat.settings"),
                        b -> Minecraft.getInstance().setScreen(new ProviderConfigScreen()))
                .bounds(innerLeft + half + ROW_GAP, secondRow, innerWidth - half - ROW_GAP,
                        BUTTON_HEIGHT).build());

        setInitialFocus(input);
        refresh();
        // Recarrega a conversa salva no servidor (se houver).
        PacketDistributor.sendToServer(new com.minecopilot.net.HistoryRequestPayload());
    }

    /**
     * Divide a largura disponivel entre botoes, respeitando um minimo.
     *
     * <p>Evita que os controles saiam do painel em telas estreitas.</p>
     */
    private static int[] split(int available, int... desired) {
        int gaps = ROW_GAP * (desired.length - 1);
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

    private void send() {
        String text = input.getValue().trim();
        if (text.isEmpty()) return;
        ClientPayloadHandlers.append(new ChatEntry(ChatEntry.Kind.USER, text, ""));
        ClientPayloadHandlers.setThinking(true);
        PacketDistributor.sendToServer(new AskPayload(text));
        input.setValue("");
        scroll = 0;
    }

    private void clearHistory() {
        ClientPayloadHandlers.clearHistory();
        PacketDistributor.sendToServer(new ClearHistoryPayload());
    }

    private void stopAgent() {
        PacketDistributor.sendToServer(new EmergencyStopPayload());
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        // Sem o fundo padrao do Minecraft (desfoque + textura de menu): o chat
        // precisa do mundo visivel atras, apenas levemente escurecido.
        // renderBackground sobrescrito abaixo garante que super.render() nao
        // redesenhe o desfoque por cima do painel.
        graphics.fillGradient(0, 0, this.width, this.height, 0x40101010, 0x80101010);
        int panelWidth = Math.min(this.width - 40, 520);
        int left = (this.width - panelWidth) / 2;
        int top = PADDING;
        int bottom = controlsTop - PADDING;

        graphics.fill(left, top, left + panelWidth, bottom, 0xC0101010);
        graphics.drawString(this.font, this.title, left + PADDING, top + PADDING, 0xFFFFFF);

        // Consumo da sessao (tokens, custo estimado e provedor ativo).
        String costLabel = ClientStatusBar.label();
        if (!costLabel.isBlank()) {
            graphics.drawString(this.font, costLabel,
                    left + panelWidth - PADDING - this.font.width(costLabel), top + PADDING, 0x9FE0A0);
        }

        int lineY = top + PADDING + 16;
        List<ChatEntry> history = ClientPayloadHandlers.history();
        int maxLines = (bottom - lineY - PADDING) / (this.font.lineHeight + 2);
        int start = Math.max(0, history.size() - maxLines - scroll);

        for (int i = start; i < history.size() && lineY < bottom - PADDING; i++) {
            ChatEntry entry = history.get(i);
            int color = switch (entry.kind()) {
                case USER -> 0xA0FFA0;
                case ASSISTANT -> 0xFFFFFF;
                case SYSTEM -> 0x9090FF;
                case ERROR -> 0xFF7070;
                case CONFIRM -> 0xFFD060;
            };
            String prefix = switch (entry.kind()) {
                case USER -> "Voce: ";
                case ASSISTANT -> "Copilot: ";
                case SYSTEM -> "";
                case ERROR -> "Erro: ";
                case CONFIRM -> "";
            };
            for (String line : wrap(prefix + entry.text(), panelWidth - PADDING * 2)) {
                if (lineY >= bottom - PADDING) break;
                graphics.drawString(this.font, line, left + PADDING, lineY, color);
                lineY += this.font.lineHeight + 2;
            }
            if (!entry.actions().isBlank() && lineY < bottom - PADDING) {
                for (String line : wrap("  Ferramentas: " + entry.actions().replace('\n', ';'),
                        panelWidth - PADDING * 2)) {
                    if (lineY >= bottom - PADDING) break;
                    graphics.drawString(this.font, line, left + PADDING, lineY, 0xAAAAAA);
                    lineY += this.font.lineHeight + 2;
                }
            }
            lineY += 2;
        }

        if (ClientPayloadHandlers.isThinking()) {
            graphics.drawString(this.font, Component.translatable("minecopilot.chat.thinking"),
                    left + PADDING, bottom - PADDING - this.font.lineHeight, 0xFFD080);
        }

        super.render(graphics, mouseX, mouseY, partialTick);
    }

    private List<String> wrap(String text, int maxWidth) {
        List<String> lines = new java.util.ArrayList<>();
        for (String paragraph : text.split("\n", -1)) {
            StringBuilder current = new StringBuilder();
            for (String word : paragraph.split(" ", -1)) {
                String candidate = current.isEmpty() ? word : current + " " + word;
                if (this.font.width(candidate) > maxWidth && !current.isEmpty()) {
                    lines.add(current.toString());
                    current = new StringBuilder(word);
                } else {
                    current = new StringBuilder(candidate);
                }
                while (this.font.width(current.toString()) > maxWidth && current.length() > 1) {
                    int cut = current.length() - 1;
                    while (cut > 1 && this.font.width(current.substring(0, cut)) > maxWidth) cut--;
                    lines.add(current.substring(0, cut));
                    current = new StringBuilder(current.substring(cut));
                }
            }
            lines.add(current.toString());
        }
        return lines;
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double horizontalAmount, double verticalAmount) {
        if (verticalAmount < 0) {
            scroll = Math.max(0, scroll - 2);
        } else {
            scroll += 2;
        }
        return true;
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (keyCode == 257 && input.isFocused()) { // Enter
            send();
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

    /**
     * Substitui o fundo padrao (desfoque + textura de menu).
     *
     * <p>{@code Screen.render} chama este metodo a cada quadro, depois do nosso
     * desenho; se ele aplicasse o desfoque, o painel e o texto ficariam
     * ofuscados por baixo. O escurecimento leve ja e desenhado no inicio de
     * {@link #render}.</p>
     */
    @Override
    public void renderBackground(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        // intencionalmente vazio (sem desfoque e sem textura de menu)
    }

    void refresh() {
        boolean pending = !ClientPayloadHandlers.pendingConfirmation().isEmpty();
        if (approveButton != null) approveButton.visible = pending;
        if (denyButton != null) denyButton.visible = pending;
    }
}
