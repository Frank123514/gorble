package net.got.client.gui;

import net.got.item.Coin;
import net.got.item.CoinWallet;
import net.got.network.BarterOfferPayload;
import net.got.network.BarterResponsePayload;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractSliderButton;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * Kingdom Come: Deliverance-inspired haggle / barter screen.
 * Shows live merchant patience, price offer slider, and turn-based counter-offers.
 */
public class NpcBarterScreen extends Screen {

    private static final int PANEL_W = 286;
    private static final int PANEL_H = 264;

    private static final int C_BG = 0xE215120F;
    private static final int C_BORDER = 0xFF6B5A3E;
    private static final int C_PARCHMENT = 0xEAE8DFCD;
    private static final int C_GOLD = 0xFFE6C87A;
    private static final int C_TEXT = 0xFFF0EAD6;
    private static final int C_MUTED = 0xFFAFA593;
    private static final int C_GOOD = 0xFF6AD46A;
    private static final int C_WARN = 0xFFE2A642;
    private static final int C_BAD = 0xFFD94A4A;

    private final @Nullable NpcTradeScreen parentTradeScreen;
    private BarterResponsePayload state;
    private long selectedOffer;

    private OfferSlider slider;
    private Button makeOfferBtn;
    private Button acceptDemandBtn;
    private Button decSmallBtn;
    private Button incSmallBtn;
    private Button decStepBtn;
    private Button incStepBtn;
    private Button closeBtn;

    private NpcBarterScreen(@Nullable NpcTradeScreen parentTradeScreen, BarterResponsePayload state) {
        super(Component.empty());
        this.parentTradeScreen = parentTradeScreen;
        this.state = state;
        this.selectedOffer = initialOffer(state);
    }

    public static void onBarterResponse(BarterResponsePayload payload) {
        Minecraft mc = Minecraft.getInstance();
        if (mc == null) return;

        if (mc.screen instanceof NpcBarterScreen barter && barter.state.entityId() == payload.entityId()) {
            barter.applyServerUpdate(payload);
            return;
        }

        NpcTradeScreen parent = (mc.screen instanceof NpcTradeScreen trade && trade.getEntityId() == payload.entityId())
                ? trade : null;

        if (payload.status() == BarterResponsePayload.STATUS_COOLDOWN && parent != null) {
            parent.onBarterFinished(false, payload.merchantLine());
            return;
        }

        mc.setScreen(new NpcBarterScreen(parent, payload));
    }

    private static long initialOffer(BarterResponsePayload s) {
        if (s.maxOffer() <= s.minOffer()) return s.merchantDemand();
        return s.playerPays()
                ? Math.max(s.minOffer(), Math.round(s.baseAmount() * 0.85))
                : Math.min(s.maxOffer(), Math.round(s.baseAmount() * 1.15));
    }

    private void applyServerUpdate(BarterResponsePayload next) {
        this.state = next;
        if (next.status() == BarterResponsePayload.STATUS_COUNTER) {
            this.selectedOffer = Mth.clamp(this.selectedOffer, next.minOffer(), next.maxOffer());
            if (slider != null) {
                slider.syncFromOffer(this.selectedOffer);
            }
        } else if (next.status() == BarterResponsePayload.STATUS_ACCEPTED) {
            this.selectedOffer = next.merchantDemand();
        }
        refreshControls();
    }

    @Override
    public boolean isPauseScreen() { return false; }

    private int panelX() {
        return (width - PANEL_W) / 2;
    }

    private int panelTop() {
        return Math.max(12, (height - PANEL_H) / 2);
    }

    private boolean isInteractive() {
        return state.status() == BarterResponsePayload.STATUS_OPEN
                || state.status() == BarterResponsePayload.STATUS_COUNTER;
    }

    @Override
    protected void init() {
        super.init();

        int px = panelX();
        int py = panelTop();
        int sliderY = py + 174;
        long span = Math.max(1L, state.maxOffer() - state.minOffer());
        double initialFrac = Mth.clamp((double) (selectedOffer - state.minOffer()) / span, 0.0, 1.0);

        slider = addRenderableWidget(new OfferSlider(
                px + 12, sliderY, PANEL_W - 24, 20, initialFrac));

        int stepY = py + 199;
        long bigStep = Math.max(1L, Math.round(state.baseAmount() * 0.05));
        decStepBtn = addRenderableWidget(Button.builder(
                Component.literal("-" + bigStep),
                btn -> nudgeOffer(-bigStep)
        ).bounds(px + 12, stepY, 56, 18).build());

        decSmallBtn = addRenderableWidget(Button.builder(
                Component.literal("-1"),
                btn -> nudgeOffer(-1L)
        ).bounds(px + 72, stepY, 38, 18).build());

        incSmallBtn = addRenderableWidget(Button.builder(
                Component.literal("+1"),
                btn -> nudgeOffer(1L)
        ).bounds(px + PANEL_W - 110, stepY, 38, 18).build());

        incStepBtn = addRenderableWidget(Button.builder(
                Component.literal("+" + bigStep),
                btn -> nudgeOffer(bigStep)
        ).bounds(px + PANEL_W - 68, stepY, 56, 18).build());

        int actY = py + PANEL_H - 28;
        makeOfferBtn = addRenderableWidget(Button.builder(
                Component.literal("Make Offer"),
                btn -> ClientPacketDistributor.sendToServer(
                        new BarterOfferPayload(state.entityId(), selectedOffer))
        ).bounds(px + 12, actY, 88, 20).build());

        acceptDemandBtn = addRenderableWidget(Button.builder(
                Component.literal("Accept"),
                btn -> ClientPacketDistributor.sendToServer(
                        new BarterOfferPayload(state.entityId(), state.merchantDemand()))
        ).bounds(px + 104, actY, 74, 20).build());

        closeBtn = addRenderableWidget(Button.builder(
                Component.literal("Cancel"),
                btn -> onClose()
        ).bounds(px + PANEL_W - 90, actY, 78, 20).build());

        refreshControls();
    }

    private void nudgeOffer(long delta) {
        if (!isInteractive()) return;
        selectedOffer = Mth.clamp(selectedOffer + delta, state.minOffer(), state.maxOffer());
        if (slider != null) {
            slider.syncFromOffer(selectedOffer);
        }
        refreshControls();
    }

    private void refreshControls() {
        boolean active = isInteractive();
        if (slider != null) slider.active = active && state.maxOffer() > state.minOffer();
        if (decStepBtn != null) decStepBtn.active = active && selectedOffer > state.minOffer();
        if (decSmallBtn != null) decSmallBtn.active = active && selectedOffer > state.minOffer();
        if (incSmallBtn != null) incSmallBtn.active = active && selectedOffer < state.maxOffer();
        if (incStepBtn != null) incStepBtn.active = active && selectedOffer < state.maxOffer();

        long wealth = Minecraft.getInstance().player != null
                ? Coin.totalWealth(Minecraft.getInstance().player.getInventory()) : 0L;
        boolean canPayOffer = !state.playerPays() || wealth >= selectedOffer;
        boolean canPayDemand = !state.playerPays() || wealth >= state.merchantDemand();

        if (makeOfferBtn != null) makeOfferBtn.active = active && canPayOffer;
        if (acceptDemandBtn != null) acceptDemandBtn.active = active && canPayDemand;
        if (closeBtn != null) {
            closeBtn.setMessage(Component.literal(active ? "Cancel" : "Done"));
        }
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float delta) {
        int px = panelX();
        int py = panelTop();
        g.fill(px - 1, py - 1, px + PANEL_W + 1, py + PANEL_H + 1, C_BORDER);
        g.fill(px, py, px + PANEL_W, py + PANEL_H, C_BG);

        String title = "Haggling with " + (state.npcName().isEmpty() ? "Merchant" : state.npcName());
        g.drawString(font, title, px + 12, py + 9, C_GOLD, true);

        int quoteY = py + 23;
        int quoteH = 44;
        int bannerStrip = switch (state.status()) {
            case BarterResponsePayload.STATUS_ACCEPTED -> 0xFF3E8C44;
            case BarterResponsePayload.STATUS_FAILED, BarterResponsePayload.STATUS_COOLDOWN -> 0xFFA12A2A;
            default -> 0xFF8C2D23;
        };
        g.fill(px + 10, quoteY, px + PANEL_W - 10, quoteY + quoteH, C_PARCHMENT);
        g.fill(px + 10, quoteY, px + 13, quoteY + quoteH, bannerStrip);
        List<FormattedCharSequence> lines = font.split(Component.literal(state.merchantLine()), PANEL_W - 30);
        int qy = quoteY + 6;
        for (int i = 0; i < Math.min(3, lines.size()); i++) {
            g.drawString(font, lines.get(i), px + 18, qy, 0xFF231B12, false);
            qy += font.lineHeight + 2;
        }

        int meterY = py + 76;
        int meterW = PANEL_W - 24;
        int patience = Mth.clamp(state.patience(), 0, 100);
        int patColor = patience >= 60 ? C_GOOD : (patience >= 30 ? C_WARN : C_BAD);
        g.drawString(font, "Merchant Patience", px + 12, meterY, C_TEXT, false);
        String pct = patience + "%";
        g.drawString(font, pct, px + 12 + meterW - font.width(pct), meterY, patColor, true);

        int barY = meterY + 12;
        g.fill(px + 12, barY, px + 12 + meterW, barY + 8, 0xFF28211A);
        int fillW = (int) Math.round(meterW * (patience / 100.0));
        if (fillW > 0) {
            g.fill(px + 12, barY, px + 12 + fillW, barY + 8, patColor);
        }
        g.fill(px + 12, barY, px + 12 + meterW, barY + 1, 0xFF554736);

        int boxY = py + 105;
        int boxH = 62;
        g.fill(px + 10, boxY, px + PANEL_W - 10, boxY + boxH, 0xBB1E1914);
        g.fill(px + 10, boxY, px + PANEL_W - 10, boxY + 1, C_BORDER);

        String dirLabel = state.playerPays() ? "Final Price (You Pay)" : "Final Payout (To You)";
        g.drawString(font, dirLabel, px + 16, boxY + 6, C_MUTED, false);

        g.drawString(font, "Base Price:", px + 16, boxY + 19, C_TEXT, false);
        String baseStr = CoinWallet.formatCompact(state.baseAmount());
        g.drawString(font, baseStr, px + PANEL_W - 16 - font.width(baseStr), boxY + 19, C_MUTED, false);

        g.drawString(font, "Merchant's Demand:", px + 16, boxY + 32, C_TEXT, false);
        String demandStr = CoinWallet.formatCompact(state.merchantDemand());
        g.drawString(font, demandStr, px + PANEL_W - 16 - font.width(demandStr), boxY + 32, C_GOLD, true);

        long diff = state.playerPays()
                ? (state.baseAmount() - selectedOffer)
                : (selectedOffer - state.baseAmount());
        String offerTag = diff > 0
                ? " (" + CoinWallet.formatCompact(diff) + (state.playerPays() ? " saved)" : " bonus)")
                : (diff < 0 ? " (" + CoinWallet.formatCompact(-diff) + " extra)" : "");
        int offerCol = diff > 0 ? C_GOOD : (diff < 0 ? C_WARN : C_TEXT);
        g.drawString(font, "Your Offer:", px + 16, boxY + 46, C_TEXT, false);
        String offerStr = CoinWallet.formatCompact(selectedOffer) + offerTag;
        g.drawString(font, offerStr, px + PANEL_W - 16 - font.width(offerStr), boxY + 46, offerCol, true);

        long wealth = Minecraft.getInstance().player != null
                ? Coin.totalWealth(Minecraft.getInstance().player.getInventory()) : 0L;
        String purse = "Purse: " + CoinWallet.formatCompact(wealth);
        g.drawString(font, purse, px + 12, py + 223,
                (!state.playerPays() || wealth >= selectedOffer) ? C_GOLD : C_BAD, false);

        super.render(g, mx, my, delta);
    }

    @Override
    public void onClose() {
        boolean accepted = state.status() == BarterResponsePayload.STATUS_ACCEPTED;
        if (parentTradeScreen != null) {
            parentTradeScreen.onBarterFinished(accepted, state.merchantLine());
            Minecraft.getInstance().setScreen(parentTradeScreen);
        } else {
            NpcInteractScreen.returnToConversation(state.entityId(), state.merchantLine());
        }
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

    private final class OfferSlider extends AbstractSliderButton {

        OfferSlider(int x, int y, int w, int h, double value) {
            super(x, y, w, h, Component.empty(), value);
            updateMessage();
        }

        void syncFromOffer(long offer) {
            long span = Math.max(1L, state.maxOffer() - state.minOffer());
            this.value = Mth.clamp((double) (offer - state.minOffer()) / span, 0.0, 1.0);
            updateMessage();
        }

        @Override
        protected void updateMessage() {
            setMessage(Component.literal("Offer: " + CoinWallet.formatAmount(selectedOffer)));
        }

        @Override
        protected void applyValue() {
            long span = Math.max(0L, state.maxOffer() - state.minOffer());
            selectedOffer = state.minOffer() + Math.round(this.value * span);
            refreshControls();
        }
    }
}
