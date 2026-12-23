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

    private EditBox input;
    private int scroll;
    private Button approveButton;
    private Button denyButton;

    public ChatScreen() {
        super(Component.translatable("minecopilot.chat.title"));
    }

    @Override
    protected void init() {
        int panelWidth = Math.min(this.width - 40, 520);
        int left = (this.width - panelWidth) / 2;
        int inputY = this.height - PADDING - INPUT_HEIGHT - BUTTON_HEIGHT - 6;

        input = new EditBox(this.font, left + PADDING, inputY, panelWidth - PADDING * 2 - 70, INPUT_HEIGHT,
                Component.translatable("minecopilot.chat.placeholder"));
        input.setMaxLength(4000);
        input.setHint(Component.translatable("minecopilot.chat.placeholder"));
        addRenderableWidget(input);

        addRenderableWidget(Button.builder(Component.translatable("minecopilot.chat.send"), b -> send())
                .bounds(left + panelWidth - PADDING - 64, inputY, 64, INPUT_HEIGHT)
                .build());

        addRenderableWidget(Button.builder(Component.translatable("minecopilot.chat.clear"),
                        b -> clearHistory())
                .bounds(left + PADDING, inputY + INPUT_HEIGHT + 6, 100, BUTTON_HEIGHT)
                .build());

        approveButton = addRenderableWidget(Button.builder(Component.literal("Sim"),
                        b -> ClientPayloadHandlers.answerConfirmation(true))
                .bounds(left + PADDING + 106, inputY + INPUT_HEIGHT + 6, 60, BUTTON_HEIGHT)
                .build());
        denyButton = addRenderableWidget(Button.builder(Component.literal("Nao"),
                        b -> ClientPayloadHandlers.answerConfirmation(false))
                .bounds(left + PADDING + 170, inputY + INPUT_HEIGHT + 6, 60, BUTTON_HEIGHT)
                .build());

        addRenderableWidget(Button.builder(Component.literal("Parar agente"), b -> stopAgent())
                .bounds(left + PADDING + 236, inputY + INPUT_HEIGHT + 6, 110, BUTTON_HEIGHT)
                .build());

        setInitialFocus(input);
        refresh();
        // Recarrega a conversa salva no servidor (se houver).
        PacketDistributor.sendToServer(new com.minecopilot.net.HistoryRequestPayload());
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
    public void tick() {
        super.tick();
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        renderBackground(graphics, mouseX, mouseY, partialTick);
        int panelWidth = Math.min(this.width - 40, 520);
        int left = (this.width - panelWidth) / 2;
        int top = PADDING;
        int bottom = this.height - PADDING - INPUT_HEIGHT - BUTTON_HEIGHT - 18;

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
        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    @Override
    public boolean isPauseScreen() {
        return !com.minecopilot.config.GeneralConfig.keepGameRunning();
    }

    void refresh() {
        boolean pending = !ClientPayloadHandlers.pendingConfirmation().isEmpty();
        if (approveButton != null) approveButton.visible = pending;
        if (denyButton != null) denyButton.visible = pending;
    }
}
