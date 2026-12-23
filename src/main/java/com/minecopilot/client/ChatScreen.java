package com.minecopilot.client;

import com.minecopilot.net.AskPayload;
import com.minecopilot.net.ClearHistoryPayload;
import com.minecopilot.net.EmergencyStopPayload;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.ArrayList;
import java.util.List;

/**
 * Tela principal do MineCopilot.
 *
 * <p>Segue o estilo do Minecraft: painel escuro translucido, fonte do jogo,
 * sem bloquear o mundo quando {@code keepGameRunning} esta ativo. A conversa
 * e a resposta chegam por pacotes do servidor, nunca por chamada direta de IA
 * no cliente.</p>
 *
 * <p>Layout: cabecalho com titulo e consumo, area de conversa com margem,
 * separacao entre mensagens e rolagem, entrada de texto com botao Enviar e
 * uma barra unica de acoes no rodape.</p>
 */
public final class ChatScreen extends Screen {
    private static final int PADDING = 10;
    private static final int INPUT_HEIGHT = 20;
    private static final int BUTTON_HEIGHT = 18;
    private static final int GAP = 6;
    private static final int LINE_GAP = 3;
    private static final int HEADER_HEIGHT = 24;
    private static final int SCROLLBAR_WIDTH = 3;

    private static final int ACCENT = 0xFF5AC8FA;
    private static final int COLOR_USER = 0xA8E6A0;
    private static final int COLOR_ASSISTANT = 0xF2F2F2;
    private static final int COLOR_SYSTEM = 0x9AA8C0;
    private static final int COLOR_ERROR = 0xFF8080;
    private static final int COLOR_CONFIRM = 0xFFD060;
    private static final int COLOR_MUTED = 0x808A9A;

    private EditBox input;
    private int scroll;
    private Button approveButton;
    private Button denyButton;
    private int panelLeft;
    private int panelWidth;
    private int footerTop;
    /** Verdadeiro quando a tecla de abertura ja foi solta e o campo pode digitar. */
    private boolean typingEnabled;

    public ChatScreen() {
        super(Component.translatable("minecopilot.chat.title"));
    }

    @Override
    protected void init() {
        panelWidth = Math.min(this.width - 40, 560);
        panelLeft = (this.width - panelWidth) / 2;
        int innerLeft = panelLeft + PADDING;
        int innerWidth = panelWidth - PADDING * 2;

        // Rodape: entrada + uma linha de acoes.
        int inputY = this.height - PADDING - INPUT_HEIGHT - GAP - BUTTON_HEIGHT;
        footerTop = inputY - GAP;

        int sendWidth = 64;
        input = new EditBox(this.font, innerLeft, inputY, innerWidth - sendWidth - GAP, INPUT_HEIGHT,
                Component.translatable("minecopilot.chat.placeholder"));
        input.setMaxLength(4000);
        input.setHint(Component.translatable("minecopilot.chat.placeholder"));
        addRenderableWidget(input);

        addRenderableWidget(new FlatButton(innerLeft + innerWidth - sendWidth, inputY, sendWidth,
                INPUT_HEIGHT, Component.translatable("minecopilot.chat.send"), b -> send(), ACCENT));

        // Barra de acoes repartida proporcionalmente: nunca sobrepoe os botoes.
        int actionsY = inputY + INPUT_HEIGHT + GAP;
        int[] actions = split(innerWidth, 90, 60, 100, 100, 110);
        int ax = innerLeft;
        approveButton = addRenderableWidget(new FlatButton(ax, actionsY, actions[0], BUTTON_HEIGHT,
                Component.translatable("minecopilot.chat.approve"),
                b -> ClientPayloadHandlers.answerConfirmation(true), COLOR_CONFIRM));
        ax += actions[0] + GAP;
        denyButton = addRenderableWidget(new FlatButton(ax, actionsY, actions[1], BUTTON_HEIGHT,
                Component.translatable("minecopilot.chat.deny"),
                b -> ClientPayloadHandlers.answerConfirmation(false), COLOR_ERROR));
        ax += actions[1] + GAP;
        addRenderableWidget(new FlatButton(ax, actionsY, actions[2], BUTTON_HEIGHT,
                Component.translatable("minecopilot.chat.clear"), b -> clearHistory(), 0xFFB0B0B0));
        ax += actions[2] + GAP;
        addRenderableWidget(new FlatButton(ax, actionsY, actions[3], BUTTON_HEIGHT,
                Component.translatable("minecopilot.chat.stop_agent"), b -> stopAgent(), COLOR_ERROR));
        ax += actions[3] + GAP;
        addRenderableWidget(new FlatButton(ax, actionsY, actions[4], BUTTON_HEIGHT,
                Component.translatable("minecopilot.chat.settings"),
                b -> Minecraft.getInstance().setScreen(new ProviderConfigScreen()), ACCENT));

        setInitialFocus(input);
        refresh();
        // Recarrega a conversa salva no servidor (se houver).
        PacketDistributor.sendToServer(new com.minecopilot.net.HistoryRequestPayload());
    }

    @Override
    public void tick() {
        super.tick();
        refresh();
        if (!typingEnabled) {
            typingEnabled = focusOnFirstChance();
        }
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

    /** Divide a largura disponivel entre botoes, respeitando um minimo de 20 px. */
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

    private void clearHistory() {
        ClientPayloadHandlers.clearHistory();
        PacketDistributor.sendToServer(new ClearHistoryPayload());
    }

    private void stopAgent() {
        PacketDistributor.sendToServer(new EmergencyStopPayload());
        ClientPayloadHandlers.setThinking(false);
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        // Sem o fundo padrao do Minecraft (desfoque + textura de menu): o chat
        // precisa do mundo visivel atras, apenas levemente escurecido.
        // renderBackground sobrescrito abaixo garante que super.render() nao
        // redesenhe o desfoque por cima do painel.
        graphics.fillGradient(0, 0, this.width, this.height, 0x40101010, 0x80101010);

        int top = PADDING;
        int panelBottom = this.height - PADDING;
        graphics.fill(panelLeft, top, panelLeft + panelWidth, panelBottom, 0xC0101010);
        graphics.renderOutline(panelLeft, top, panelWidth, panelBottom - top, 0x30FFFFFF);

        // Cabecalho: titulo a esquerda, consumo a direita.
        graphics.drawString(this.font, this.title, panelLeft + PADDING, top + 8, 0xFFFFFF);
        int headerRight = panelLeft + panelWidth - PADDING;
        String costLabel = ClientStatusBar.label();
        if (!costLabel.isBlank()) {
            String fitted = fit(costLabel, panelWidth / 2);
            graphics.drawString(this.font, fitted, headerRight - this.font.width(fitted),
                    top + 8, 0x9FE0A0);
            headerRight -= this.font.width(fitted) + GAP * 2;
        }
        if (ClientPayloadHandlers.isThinking()) {
            String thinking = Component.translatable("minecopilot.chat.thinking").getString();
            String fitted = fit(thinking, headerRight - panelLeft - PADDING
                    - this.font.width(this.title) - GAP * 2);
            graphics.drawString(this.font, fitted, headerRight - this.font.width(fitted),
                    top + 8, 0xFFD080);
        }
        int lineY = top + HEADER_HEIGHT;
        graphics.hLine(panelLeft + PADDING, panelLeft + panelWidth - PADDING, lineY - 2, 0x30FFFFFF);

        String action = ClientPayloadHandlers.pendingConfirmation();
        if (!action.isEmpty()) {
            int space = panelWidth - 2 * PADDING;
            var details = font.split(Component.literal(action), space);
            int y = lineY + 2;
            graphics.drawString(font, fit("Aprovar ou recusar em " + ClientPayloadHandlers.secondsRemaining()
                    + " s", space), panelLeft + PADDING, y, COLOR_CONFIRM);
            for (var line : details) {
                y += font.lineHeight + 1;
                graphics.drawString(font, line, panelLeft + PADDING, y, 0xFFFFFF);
            }
            lineY = y + font.lineHeight + GAP;
        }
        if (lineY < footerTop - PADDING) drawConversation(graphics, lineY, footerTop - PADDING);

        super.render(graphics, mouseX, mouseY, partialTick);
    }

    /**
     * Desenha a conversa ancorada embaixo (a mensagem mais nova por ultimo) e
     * rola para tras conforme {@link #scroll}, recortando o que sai da area.
     */
    private void drawConversation(GuiGraphics graphics, int top, int bottom) {
        List<ChatEntry> history = ClientPayloadHandlers.history();
        int textWidth = panelWidth - PADDING * 2 - SCROLLBAR_WIDTH - 2;
        int lineHeight = this.font.lineHeight + LINE_GAP;
        int available = bottom - top;

        if (history.isEmpty()) {
            graphics.drawString(this.font, Component.translatable("minecopilot.chat.empty"),
                    panelLeft + PADDING, top, COLOR_MUTED);
            return;
        }

        List<List<String>> lines = new ArrayList<>(history.size());
        List<List<String>> actionLines = new ArrayList<>(history.size());
        int[] heights = new int[history.size()];
        int total = 0;
        for (int i = 0; i < history.size(); i++) {
            ChatEntry entry = history.get(i);
            List<String> body = wrap(prefix(entry) + display(entry), textWidth);
            List<String> actions = entry.actions().isBlank() ? List.of()
                    : wrap("  " + entry.actions().replace('\n', ';'), textWidth);
            lines.add(body);
            actionLines.add(actions);
            heights[i] = (body.size() + actions.size()) * lineHeight + GAP;
            total += heights[i];
        }

        int maxScroll = Math.max(0, total - available);
        scroll = Math.max(0, Math.min(scroll, maxScroll));

        graphics.enableScissor(panelLeft, top, panelLeft + panelWidth, bottom);
        int y = bottom + scroll; // borda inferior da proxima mensagem a desenhar
        for (int i = history.size() - 1; i >= 0 && y > top; i--) {
            int blockHeight = (lines.get(i).size() + actionLines.get(i).size()) * lineHeight;
            int entryTop = y - blockHeight;
            int cursor = entryTop;
            int color = colorFor(history.get(i).kind());
            for (String line : lines.get(i)) {
                graphics.drawString(this.font, line, panelLeft + PADDING, cursor, color);
                cursor += lineHeight;
            }
            for (String line : actionLines.get(i)) {
                graphics.drawString(this.font, line, panelLeft + PADDING, cursor, COLOR_MUTED);
                cursor += lineHeight;
            }
            y = entryTop - GAP;
        }
        graphics.disableScissor();

        if (maxScroll > 0) {
            int thumbHeight = Math.max(12, available * available / total);
            int thumbTop = top + (available - thumbHeight) * scroll / maxScroll;
            int x = panelLeft + panelWidth - PADDING + 2;
            graphics.fill(x, top, x + SCROLLBAR_WIDTH, top + available, 0x30FFFFFF);
            graphics.fill(x, thumbTop, x + SCROLLBAR_WIDTH, thumbTop + thumbHeight, 0x90FFFFFF);
        }
    }

    private static String prefix(ChatEntry entry) {
        return switch (entry.kind()) {
            case USER -> "Voce: ";
            case ASSISTANT -> "Copilot: ";
            case SYSTEM -> "";
            case ERROR -> "Erro: ";
            case CONFIRM -> "";
        };
    }

    /**
     * Texto seguro para exibir: chaves coladas no chat sao mascaradas.
     *
     * <p>O historico fica salvo no mundo, entao uma chave digitada na conversa
     * nunca deve ser mostrada inteira de novo.</p>
     */
    private static String display(ChatEntry entry) {
        return com.minecopilot.security.Redaction.redact(entry.text());
    }

    private static int colorFor(ChatEntry.Kind kind) {
        return switch (kind) {
            case USER -> COLOR_USER;
            case ASSISTANT -> COLOR_ASSISTANT;
            case SYSTEM -> COLOR_SYSTEM;
            case ERROR -> COLOR_ERROR;
            case CONFIRM -> COLOR_CONFIRM;
        };
    }

    /** Corta um texto longo com reticencias para caber na largura. */
    private String fit(String text, int maxWidth) {
        if (this.font.width(text) <= maxWidth) return text;
        String cut = text;
        while (cut.length() > 1 && this.font.width(cut + "…") > maxWidth) {
            cut = cut.substring(0, cut.length() - 1);
        }
        return cut + "…";
    }

    private List<String> wrap(String text, int maxWidth) {
        List<String> out = new ArrayList<>();
        for (String paragraph : text.split("\n", -1)) {
            StringBuilder current = new StringBuilder();
            for (String word : paragraph.split(" ", -1)) {
                String candidate = current.isEmpty() ? word : current + " " + word;
                if (this.font.width(candidate) > maxWidth && !current.isEmpty()) {
                    out.add(current.toString());
                    current = new StringBuilder(word);
                } else {
                    current = new StringBuilder(candidate);
                }
                while (this.font.width(current.toString()) > maxWidth && current.length() > 1) {
                    int cut = current.length() - 1;
                    while (cut > 1 && this.font.width(current.substring(0, cut)) > maxWidth) cut--;
                    out.add(current.substring(0, cut));
                    current = new StringBuilder(current.substring(cut));
                }
            }
            out.add(current.toString());
        }
        return out;
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double horizontalAmount, double verticalAmount) {
        scroll = Math.max(0, scroll + (verticalAmount < 0 ? -2 : 2) * (this.font.lineHeight + LINE_GAP));
        return true;
    }

    /**
     * O campo so recebe foco quando a tecla que abriu o chat (K) ja foi solta.
     * Focar antes disso faria a propria tecla de abertura virar texto.
     */
    private boolean focusOnFirstChance() {
        if (KeyBindings.OPEN_CHAT.isDown()) return false;
        if (!input.isFocused()) input.setFocused(true);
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
