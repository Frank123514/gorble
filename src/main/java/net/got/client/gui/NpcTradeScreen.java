package net.got.client.gui;

import net.got.event.entity.npc.NpcDialogue;
import net.got.event.entity.npc.data.NpcOccupation;
import net.got.event.entity.npc.data.NpcTrades;
import net.got.item.Coin;
import net.got.item.CoinWallet;
import net.got.network.ExecuteTradeBasketPayload;
import net.got.network.StartBarterPayload;
import net.got.network.TradeResultPayload;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;

import java.util.Arrays;
import java.util.List;

/**
 * KCD-inspired Trade & Basket screen allowing direct payment or entry into Barter/Haggle.
 */
public class NpcTradeScreen extends Screen {

    private static final int PANEL_W = 286;
    private static final int ROW_H = 26;
    private static final int VISIBLE_ROWS = 5;

    private static final int C_BG = 0xE215120F;
    private static final int C_BORDER = 0xFF6B5A3E;
    private static final int C_PARCHMENT = 0xEAE8DFCD;
    private static final int C_ROW = 0xAA221D18;
    private static final int C_ROW_SEL = 0xCC33291E;
    private static final int C_GOLD = 0xFFE6C87A;
    private static final int C_TEXT = 0xFFF0EAD6;
    private static final int C_MUTED = 0xFFAFA593;
    private static final int C_GOOD = 0xFF7AD67A;
    private static final int C_BAD = 0xFFE06C6C;

    private final int entityId;
    private final NpcOccupation occupation;
    private final String npcName;
    private final List<NpcTrades.BuyOffer> buyOffers;
    private final List<NpcTrades.SellOffer> sellOffers;
    private final int[] buyCounts;
    private final int[] sellCounts;

    private int tab = 0; // 0 = Buy, 1 = Sell
    private int scrollY = 0;
    private String merchantLine;
    private boolean merchantLineError;

    private Button confirmBtn;
    private Button barterBtn;
    private Button clearBtn;

    private NpcTradeScreen(int entityId, String occupationId, String npcName) {
        super(Component.empty());
        this.entityId = entityId;
        this.occupation = NpcOccupation.fromString(occupationId);
        this.npcName = npcName == null ? "" : npcName;
        this.buyOffers = NpcTrades.getBuyOffers(this.occupation);
        this.sellOffers = NpcTrades.getSellOffers(this.occupation);
        this.buyCounts = new int[this.buyOffers.size()];
        this.sellCounts = new int[this.sellOffers.size()];
        this.merchantLine = NpcDialogue.randomTradeOpen(RandomSource.create());
    }

    public static void open(int entityId, String occupationId, String npcName) {
        Minecraft mc = Minecraft.getInstance();
        if (mc != null) {
            mc.setScreen(new NpcTradeScreen(entityId, occupationId, npcName));
        }
    }

    public static void onTradeResult(TradeResultPayload payload) {
        Minecraft mc = Minecraft.getInstance();
        if (mc != null && mc.screen instanceof NpcTradeScreen screen && screen.entityId == payload.entityId()) {
            screen.merchantLine = payload.message();
            screen.merchantLineError = !payload.success();
            if (payload.success()) {
                screen.clearBasket();
            }
            screen.refreshButtons();
        }
    }

    public void onBarterFinished(boolean accepted, String line) {
        if (accepted) {
            clearBasket();
        }
        if (line != null && !line.isEmpty()) {
            merchantLine = line;
            merchantLineError = !accepted;
        }
        refreshButtons();
    }

    public int getEntityId() {
        return entityId;
    }

    @Override
    public boolean isPauseScreen() { return false; }

    private int panelX() {
        return (width - PANEL_W) / 2;
    }

    private int panelHeight() {
        return Math.min(height - 24, 304);
    }

    private int panelTop() {
        return Math.max(12, (height - panelHeight()) / 2);
    }

    private int listTop() {
        return panelTop() + 92;
    }

    private int visibleRows() {
        int available = panelHeight() - 92 - 80;
        return Math.max(3, Math.min(VISIBLE_ROWS, available / ROW_H));
    }

    @Override
    protected void init() {
        super.init();

        int px = panelX();
        int py = panelTop();
        int ph = panelHeight();
        int btnY = py + ph - 26;

        confirmBtn = addRenderableWidget(Button.builder(
                Component.literal("Deal"),
                btn -> ClientPacketDistributor.sendToServer(
                        new ExecuteTradeBasketPayload(entityId, buyCounts.clone(), sellCounts.clone()))
        ).bounds(px + 8, btnY, 64, 18).build());

        barterBtn = addRenderableWidget(Button.builder(
                Component.literal("Haggle"),
                btn -> ClientPacketDistributor.sendToServer(
                        new StartBarterPayload(entityId, buyCounts.clone(), sellCounts.clone()))
        ).bounds(px + 76, btnY, 66, 18).build());

        clearBtn = addRenderableWidget(Button.builder(
                Component.literal("Clear"),
                btn -> {
                    clearBasket();
                    refreshButtons();
                }
        ).bounds(px + 146, btnY, 54, 18).build());

        addRenderableWidget(Button.builder(
                Component.literal("Back"),
                btn -> onClose()
        ).bounds(px + PANEL_W - 72, btnY, 64, 18).build());

        refreshButtons();
    }

    private void clearBasket() {
        Arrays.fill(buyCounts, 0);
        Arrays.fill(sellCounts, 0);
    }

    private BasketSummary computeSummary() {
        long buyTotal = 0L;
        long sellTotal = 0L;
        boolean hasItems = false;

        for (int i = 0; i < buyOffers.size(); i++) {
            int q = buyCounts[i];
            if (q > 0) {
                hasItems = true;
                buyTotal += buyOffers.get(i).halfpennyValue() * q;
            }
        }
        for (int i = 0; i < sellOffers.size(); i++) {
            int q = sellCounts[i];
            if (q > 0) {
                hasItems = true;
                sellTotal += sellOffers.get(i).halfpennyValue() * q;
            }
        }

        Minecraft mc = Minecraft.getInstance();
        Inventory inv = mc.player != null ? mc.player.getInventory() : null;
        long wealth = inv != null ? Coin.totalWealth(inv) : 0L;
        long net = buyTotal - sellTotal;
        boolean canAfford = net <= 0 || wealth >= net;

        boolean hasSellItems = true;
        if (inv != null) {
            for (int i = 0; i < sellOffers.size(); i++) {
                int q = sellCounts[i];
                if (q > 0 && CoinWallet.countItem(inv, sellOffers.get(i).costItem()) < sellOffers.get(i).costCount() * q) {
                    hasSellItems = false;
                    break;
                }
            }
        }
        return new BasketSummary(buyTotal, sellTotal, net, wealth, hasItems, canAfford && hasSellItems);
    }

    private void refreshButtons() {
        BasketSummary sum = computeSummary();
        if (confirmBtn != null) confirmBtn.active = sum.hasItems() && sum.executable();
        if (barterBtn != null) barterBtn.active = sum.hasItems() && sum.net() != 0L;
        if (clearBtn != null) clearBtn.active = sum.hasItems();
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float delta) {
        int px = panelX();
        int py = panelTop();
        int ph = panelHeight();

        g.fill(px - 1, py - 1, px + PANEL_W + 1, py + ph + 1, C_BORDER);
        g.fill(px, py, px + PANEL_W, py + ph, C_BG);

        String title = (npcName.isEmpty() ? occupation.label : npcName) + " (" + occupation.label + ")";
        g.drawString(font, title, px + 10, py + 8, C_GOLD, true);

        int quoteY = py + 21;
        int quoteH = 38;
        g.fill(px + 8, quoteY, px + PANEL_W - 8, quoteY + quoteH, C_PARCHMENT);
        g.fill(px + 8, quoteY, px + 11, quoteY + quoteH, merchantLineError ? 0xFFA12A2A : 0xFF8C2D23);
        List<FormattedCharSequence> lines = font.split(Component.literal(merchantLine), PANEL_W - 28);
        int qy = quoteY + 6;
        for (int i = 0; i < Math.min(3, lines.size()); i++) {
            g.drawString(font, lines.get(i), px + 16, qy, 0xFF231B12, false);
            qy += font.lineHeight + 1;
        }

        int tabY = py + 65;
        drawTab(g, px + 8, tabY, 88, 18, "Buy Wares", tab == 0, mx, my);
        drawTab(g, px + 100, tabY, 88, 18, "Sell Goods", tab == 1, mx, my);

        BasketSummary sum = computeSummary();
        String purseText = CoinWallet.formatCompact(sum.wealth());
        g.drawString(font, purseText, px + PANEL_W - 10 - font.width(purseText), tabY + 5, C_GOLD, true);

        int listY = listTop();
        int vis = visibleRows();
        int totalRows = tab == 0 ? buyOffers.size() : sellOffers.size();
        int maxScroll = Math.max(0, totalRows - vis);
        if (scrollY > maxScroll) scrollY = maxScroll;

        Inventory inv = Minecraft.getInstance().player != null
                ? Minecraft.getInstance().player.getInventory() : null;

        for (int i = 0; i < vis; i++) {
            int idx = scrollY + i;
            if (idx >= totalRows) break;
            int ry = listY + i * ROW_H;
            int rx = px + 8;
            int rw = PANEL_W - 16;

            int qty = tab == 0 ? buyCounts[idx] : sellCounts[idx];
            boolean hovered = mx >= rx && mx <= rx + rw && my >= ry && my < ry + ROW_H - 2;
            int bg = qty > 0 ? C_ROW_SEL : (hovered ? 0xBB2C241C : C_ROW);
            g.fill(rx, ry, rx + rw, ry + ROW_H - 2, bg);
            if (qty > 0) {
                g.fill(rx, ry, rx + 2, ry + ROW_H - 2, C_GOLD);
            }

            if (tab == 0) {
                NpcTrades.BuyOffer offer = buyOffers.get(idx);
                ItemStack stack = offer.payStack();
                g.renderItem(stack, rx + 4, ry + 4);
                String label = offer.payCount() + "x " + stack.getHoverName().getString();
                if (font.width(label) > 122) {
                    label = font.plainSubstrByWidth(label, 118) + "..";
                }
                g.drawString(font, label, rx + 24, ry + 3, C_TEXT, false);
                g.drawString(font, CoinWallet.formatCompact(offer.halfpennyValue()), rx + 24, ry + 13, C_GOLD, false);
            } else {
                NpcTrades.SellOffer offer = sellOffers.get(idx);
                ItemStack stack = offer.costStack();
                int held = inv != null ? CoinWallet.countItem(inv, offer.costItem()) : 0;
                g.renderItem(stack, rx + 4, ry + 4);
                String label = offer.costCount() + "x " + stack.getHoverName().getString() + " (" + held + ")";
                if (font.width(label) > 122) {
                    label = font.plainSubstrByWidth(label, 118) + "..";
                }
                int col = held >= offer.costCount() ? C_TEXT : C_MUTED;
                g.drawString(font, label, rx + 24, ry + 3, col, false);
                g.drawString(font, "+" + CoinWallet.formatCompact(offer.halfpennyValue()), rx + 24, ry + 13, C_GOOD, false);
            }

            int minusX = rx + rw - 54;
            int plusX = rx + rw - 20;
            int btnTop = ry + 4;
            drawMiniBtn(g, minusX, btnTop, 16, 16, "-", qty > 0, mx, my);
            String qStr = String.valueOf(qty);
            g.drawString(font, qStr, minusX + 16 + (18 - font.width(qStr)) / 2, ry + 8,
                    qty > 0 ? C_GOLD : C_MUTED, false);
            drawMiniBtn(g, plusX, btnTop, 16, 16, "+", true, mx, my);
        }

        int sumY = py + ph - 74;
        g.fill(px + 8, sumY, px + PANEL_W - 8, sumY + 42, 0xCC1E1914);
        g.fill(px + 8, sumY, px + PANEL_W - 8, sumY + 1, C_BORDER);

        String buyLine = "Buy: " + CoinWallet.formatCompact(sum.buyTotal());
        String sellLine = "Sell: " + CoinWallet.formatCompact(sum.sellTotal());
        g.drawString(font, buyLine, px + 14, sumY + 6, C_TEXT, false);
        g.drawString(font, sellLine, px + PANEL_W - 14 - font.width(sellLine), sumY + 6, C_GOOD, false);

        String netLabel;
        int netCol;
        if (!sum.hasItems()) {
            netLabel = "Select items to trade or haggle";
            netCol = C_MUTED;
        } else if (sum.net() > 0) {
            netLabel = "You Pay: " + CoinWallet.formatAmount(sum.net());
            netCol = sum.canAfford() ? C_GOLD : C_BAD;
        } else if (sum.net() < 0) {
            netLabel = "Merchant Pays: " + CoinWallet.formatAmount(-sum.net());
            netCol = C_GOOD;
        } else {
            netLabel = "Even Swap: 0 Halfpennies";
            netCol = C_TEXT;
        }
        g.drawString(font, netLabel, px + 14, sumY + 20, netCol, true);

        super.render(g, mx, my, delta);
    }

    private void drawTab(GuiGraphics g, int x, int y, int w, int h, String label, boolean selected, int mx, int my) {
        boolean hov = mx >= x && mx <= x + w && my >= y && my <= y + h;
        g.fill(x, y, x + w, y + h, selected ? 0xFF3A2F22 : (hov ? 0xCC2A221A : 0xAA1B1612));
        if (selected) {
            g.fill(x, y + h - 2, x + w, y + h, C_GOLD);
        }
        int tw = font.width(label);
        g.drawString(font, label, x + (w - tw) / 2, y + 5, selected ? C_GOLD : C_MUTED, true);
    }

    private void drawMiniBtn(GuiGraphics g, int x, int y, int w, int h, String label, boolean enabled, int mx, int my) {
        boolean hov = enabled && mx >= x && mx <= x + w && my >= y && my <= y + h;
        g.fill(x, y, x + w, y + h, !enabled ? 0x55181512 : (hov ? 0xFF4B3D2C : 0xCC2E251C));
        g.drawString(font, label, x + (w - font.width(label)) / 2, y + 4,
                !enabled ? C_MUTED : C_TEXT, false);
    }

    @Override
    public boolean mouseClicked(net.minecraft.client.input.MouseButtonEvent event, boolean doubleClick) {
        double mx = event.x();
        double my = event.y();
        int px = panelX();
        int py = panelTop();
        int tabY = py + 65;

        if (event.button() == 0) {
            if (inRect(mx, my, px + 8, tabY, 88, 18)) {
                tab = 0;
                scrollY = 0;
                return true;
            }
            if (inRect(mx, my, px + 100, tabY, 88, 18)) {
                tab = 1;
                scrollY = 0;
                return true;
            }
        }

        int listY = listTop();
        int vis = visibleRows();
        int totalRows = tab == 0 ? buyOffers.size() : sellOffers.size();
        for (int i = 0; i < vis; i++) {
            int idx = scrollY + i;
            if (idx >= totalRows) break;
            int ry = listY + i * ROW_H;
            int rx = px + 8;
            int rw = PANEL_W - 16;

            int minusX = rx + rw - 54;
            int plusX = rx + rw - 20;
            int btnTop = ry + 4;

            if (event.button() == 0 && inRect(mx, my, minusX, btnTop, 16, 16)) {
                adjustCount(idx, -1);
                return true;
            }
            if (event.button() == 0 && inRect(mx, my, plusX, btnTop, 16, 16)) {
                adjustCount(idx, 1);
                return true;
            }
            if (inRect(mx, my, rx, ry, rw - 58, ROW_H - 2)) {
                if (event.button() == 0) adjustCount(idx, 1);
                else if (event.button() == 1) adjustCount(idx, -1);
                return true;
            }
        }

        return super.mouseClicked(event, doubleClick);
    }

    private void adjustCount(int idx, int delta) {
        if (tab == 0) {
            buyCounts[idx] = Math.max(0, Math.min(99, buyCounts[idx] + delta));
        } else {
            sellCounts[idx] = Math.max(0, Math.min(99, sellCounts[idx] + delta));
        }
        refreshButtons();
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double dx, double dy) {
        int totalRows = tab == 0 ? buyOffers.size() : sellOffers.size();
        int maxScroll = Math.max(0, totalRows - visibleRows());
        if (dy < 0) scrollY = Math.min(maxScroll, scrollY + 1);
        else if (dy > 0) scrollY = Math.max(0, scrollY - 1);
        return true;
    }

    @Override
    public void onClose() {
        NpcInteractScreen.returnToConversation(entityId, merchantLine);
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

    private static boolean inRect(double x, double y, int rx, int ry, int rw, int rh) {
        return x >= rx && x <= rx + rw && y >= ry && y <= ry + rh;
    }

    private record BasketSummary(
            long buyTotal, long sellTotal, long net, long wealth, boolean hasItems, boolean executable) {
        boolean canAfford() {
            return net <= 0 || wealth >= net;
        }
    }
}
