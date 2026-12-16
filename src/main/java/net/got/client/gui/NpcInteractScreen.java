package net.got.client.gui;

import net.got.event.entity.npc.data.NpcOccupation;
import net.got.item.Coin;
import net.got.item.CoinWallet;
import net.got.network.CloseInteractScreenPayload;
import net.got.network.RequestTradeMenuPayload;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;

import java.util.ArrayList;
import java.util.List;

/**
 * KCD-inspired NPC dialogue screen positioned below center so the stationary NPC
 * remains clearly visible in normal view while conversing.
 */
public class NpcInteractScreen extends Screen {

    private static final int MAX_LINE_W = 240;
    private static final int OPTION_H = 18;
    private static final int OPTION_GAP = 4;

    private static NpcInteractScreen lastOpened;

    private final int entityId;
    private final String occupationId;
    private final String npcName;
    private final String militaryTitle;
    private final String dialogueLine;
    private final NpcOccupation occupation;

    private final List<DialogueOption> options = new ArrayList<>();
    private int speechBoxX;
    private int speechBoxY;
    private int speechBoxW;
    private int speechBoxH;
    private int optionsStartY;

    private record DialogueOption(String label, int accentColor, Runnable action) {}

    private NpcInteractScreen(int entityId, String occupationId,
                              String npcName, String militaryTitle, String dialogueLine) {
        super(Component.empty());
        this.entityId = entityId;
        this.occupationId = occupationId == null ? "none" : occupationId;
        this.npcName = npcName == null ? "" : npcName;
        this.militaryTitle = militaryTitle == null ? "" : militaryTitle;
        this.dialogueLine = dialogueLine == null ? "" : dialogueLine;
        this.occupation = NpcOccupation.fromString(this.occupationId);
    }

    public static void open(int entityId, String occupationId,
                            String npcName, String militaryTitle, String dialogueLine) {
        Minecraft mc = Minecraft.getInstance();
        if (mc != null) {
            NpcInteractScreen screen = new NpcInteractScreen(
                    entityId, occupationId, npcName, militaryTitle, dialogueLine);
            lastOpened = screen;
            mc.setScreen(screen);
        }
    }

    public static void returnToConversation(int entityId, String updatedLine) {
        Minecraft mc = Minecraft.getInstance();
        if (mc == null) return;
        if (lastOpened != null && lastOpened.entityId == entityId) {
            String nextLine = (updatedLine == null || updatedLine.isEmpty())
                    ? lastOpened.dialogueLine : updatedLine;
            NpcInteractScreen refreshed = new NpcInteractScreen(
                    lastOpened.entityId,
                    lastOpened.occupationId,
                    lastOpened.npcName,
                    lastOpened.militaryTitle,
                    nextLine);
            lastOpened = refreshed;
            mc.setScreen(refreshed);
        } else {
            ClientPacketDistributor.sendToServer(new CloseInteractScreenPayload(entityId));
            mc.setScreen(null);
        }
    }

    private boolean isCivilian() { return militaryTitle.isEmpty(); }

    private boolean canTrade() { return isCivilian() && occupation.canTrade(); }

    @Override
    public boolean isPauseScreen() { return false; }

    @Override
    protected void init() {
        super.init();

        options.clear();
        if (canTrade()) {
            options.add(new DialogueOption("Show me your wares. (Trade & Barter)", 0xFFD9A441, () ->
                    ClientPacketDistributor.sendToServer(new RequestTradeMenuPayload(entityId))));
            options.add(new DialogueOption("Can you exchange some coins?", 0xFFB8C4D0, () ->
                    Minecraft.getInstance().setScreen(new NpcCoinExchangeScreen(entityId, this))));
            options.add(new DialogueOption("Farewell.", 0xFFA89F91, this::onClose));
        } else {
            options.add(new DialogueOption("Farewell, safe travels.", 0xFFA89F91, this::onClose));
        }

        List<FormattedCharSequence> wrapped = wrappedDialogue();
        int textMaxW = 170;
        for (FormattedCharSequence line : wrapped) {
            textMaxW = Math.max(textMaxW, font.width(line));
        }
        for (DialogueOption opt : options) {
            textMaxW = Math.max(textMaxW, font.width(opt.label()) + 16);
        }

        speechBoxW = Math.min(MAX_LINE_W + 28, Math.max(210, textMaxW + 24));
        speechBoxH = 10 + wrapped.size() * (font.lineHeight + 2) + 8;
        speechBoxX = (width - speechBoxW) / 2;

        int totalBlockH = 14 + speechBoxH + 8 + options.size() * (OPTION_H + OPTION_GAP);
        int maxBottom = height - 16;
        speechBoxY = Math.min(height / 2 + 24, maxBottom - (totalBlockH - 14));
        speechBoxY = Math.max(28, speechBoxY);
        optionsStartY = speechBoxY + speechBoxH + 8;
    }

    private List<FormattedCharSequence> wrappedDialogue() {
        String text = dialogueLine.isEmpty() ? "Good day to you." : dialogueLine;
        return font.split(Component.literal(text), MAX_LINE_W);
    }

    private String roleLabel() {
        if (!isCivilian()) {
            return militaryTitle;
        }
        return switch (occupationId) {
            case "none" -> "Smallfolk";
            case "beggar" -> "Beggar";
            default -> occupation.isEmployed() ? occupation.label : capitalize(occupationId);
        };
    }

    private String headerLabel() {
        String role = roleLabel();
        return npcName.isEmpty() ? role : npcName + " - " + role;
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float delta) {
        // NPC Name & Role header centered above speech box
        g.drawString(font, headerLabel(), speechBoxX + 2, speechBoxY - 12, 0xFFE6C87A, true);

        Minecraft mc = Minecraft.getInstance();
        if (mc.player != null) {
            String purse = "Purse: " + CoinWallet.formatCompact(Coin.totalWealth(mc.player.getInventory()));
            g.drawString(font, purse, speechBoxX + speechBoxW - font.width(purse), speechBoxY - 12, 0xFFF5E6C4, true);
        }

        // Parchment dialogue banner
        g.fill(speechBoxX - 1, speechBoxY - 1, speechBoxX + speechBoxW + 1, speechBoxY + speechBoxH + 1, 0xFF3A2F22);
        g.fill(speechBoxX, speechBoxY, speechBoxX + speechBoxW, speechBoxY + speechBoxH, 0xEAE8DFCD);
        g.fill(speechBoxX, speechBoxY, speechBoxX + 3, speechBoxY + speechBoxH, 0xFF8C2D23);

        int ty = speechBoxY + 9;
        for (FormattedCharSequence line : wrappedDialogue()) {
            g.drawString(font, line, speechBoxX + 12, ty, 0xFF231B12, false);
            ty += font.lineHeight + 2;
        }

        // Selectable dialogue choices directly below banner
        for (int i = 0; i < options.size(); i++) {
            DialogueOption opt = options.get(i);
            int oy = optionsStartY + i * (OPTION_H + OPTION_GAP);
            boolean hovered = mx >= speechBoxX && mx <= speechBoxX + speechBoxW
                    && my >= oy && my <= oy + OPTION_H;

            g.fill(speechBoxX, oy, speechBoxX + speechBoxW, oy + OPTION_H,
                    hovered ? 0xCC1E1812 : 0x9914100D);
            if (hovered) {
                g.fill(speechBoxX, oy, speechBoxX + 2, oy + OPTION_H, opt.accentColor());
            }

            g.drawString(font, "\u25C6", speechBoxX + 7, oy + 5,
                    hovered ? opt.accentColor() : 0xFF8E7B5E, true);
            g.drawString(font, opt.label(), speechBoxX + 19, oy + 5,
                    hovered ? 0xFFFFFFFF : 0xFFDCD3C2, true);
        }

        super.render(g, mx, my, delta);
    }

    @Override
    public boolean mouseClicked(net.minecraft.client.input.MouseButtonEvent event, boolean doubleClick) {
        if (event.button() == 0) {
            double mx = event.x();
            double my = event.y();
            for (int i = 0; i < options.size(); i++) {
                int oy = optionsStartY + i * (OPTION_H + OPTION_GAP);
                if (mx >= speechBoxX && mx <= speechBoxX + speechBoxW && my >= oy && my <= oy + OPTION_H) {
                    options.get(i).action().run();
                    return true;
                }
            }
        }
        return super.mouseClicked(event, doubleClick);
    }

    @Override
    public void onClose() {
        ClientPacketDistributor.sendToServer(new CloseInteractScreenPayload(entityId));
        super.onClose();
    }

    @Override
    public boolean keyPressed(net.minecraft.client.input.KeyEvent event) {
        if (event.key() == 256) {
            onClose();
            return true;
        }
        return super.keyPressed(event);
    }

    @Override
    public void renderBackground(GuiGraphics g, int mx, int my, float delta) {}

    private static String capitalize(String s) {
        return s == null || s.isEmpty() ? s
                : Character.toUpperCase(s.charAt(0)) + s.substring(1);
    }
}
