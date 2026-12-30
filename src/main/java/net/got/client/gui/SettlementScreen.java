package net.got.client.gui;

import net.got.network.SettlementInfoPayload;
import net.got.network.SettlementRefreshPayload;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;

/** The charter's overview, drawn on the vanilla grey panel. */
public class SettlementScreen extends Screen {

    private static final Identifier PANEL = Identifier.withDefaultNamespace("textures/gui/demo_background.png");
    private static final int W = 248;
    private static final int H = 166;
    private static final int TEXT = 0xFF404040;

    private final SettlementInfoPayload info;

    private SettlementScreen(SettlementInfoPayload info) {
        super(Component.literal("Settlement Charter"));
        this.info = info;
    }

    public static void open(SettlementInfoPayload info) {
        Minecraft.getInstance().setScreen(new SettlementScreen(info));
    }

    @Override
    protected void init() {
        int x = (width - W) / 2;
        int y = (height - H) / 2;
        addRenderableWidget(Button.builder(Component.literal("Refresh"),
                        b -> ClientPacketDistributor.sendToServer(new SettlementRefreshPayload(info.pos())))
                .bounds(x + 14, y + 138, 70, 20).build());
        addRenderableWidget(Button.builder(Component.literal("Done"), b -> onClose())
                .bounds(x + W - 84, y + 138, 70, 20).build());
    }

    @Override
    public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float delta) {
        super.renderBackground(g, mouseX, mouseY, delta);
        g.blit(RenderPipelines.GUI_TEXTURED, PANEL, (width - W) / 2, (height - H) / 2, 0.0F, 0.0F, W, H, 256, 256);
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float delta) {
        super.render(g, mouseX, mouseY, delta);
        int x = (width - W) / 2;
        int y = (height - H) / 2;
        g.drawString(font, title, x + (W - font.width(title)) / 2, y + 9, TEXT, false);

        g.renderItem(new ItemStack(Items.RED_BED), x + 14, y + 26);
        g.drawString(font, "Homes: " + info.homes(), x + 34, y + 25, TEXT, false);
        g.drawString(font, "Beds: " + info.beds(), x + 34, y + 35, TEXT, false);
        g.drawString(font, "Families: " + info.families(), x + 34, y + 45, TEXT, false);
        g.renderItem(new ItemStack(Items.PLAYER_HEAD), x + 14, y + 60);
        g.drawString(font, "Settlers: " + info.settlers(), x + 34, y + 61, TEXT, false);
        g.drawString(font, "Jobless: " + info.jobless(), x + 34, y + 72, TEXT, false);
        g.renderItem(new ItemStack(Items.BELL), x + 14, y + 89);
        g.drawString(font, info.rank(), x + 34, y + 93, TEXT, false);

        g.drawString(font, "Workshops", x + 132, y + 26, TEXT, false);
        int line = y + 38;
        for (String shop : info.workshops().isEmpty() ? new String[]{"None yet"} : info.workshops().split("\n")) {
            g.drawString(font, shop, x + 132, line, TEXT, false);
            line += 10;
        }
        if (info.noRoof() > 0) g.drawString(font, "Beds with no roof: " + info.noRoof(), x + 14, y + 113, 0xFFAA0000, false);
        if (info.noDoor() > 0) g.drawString(font, "Beds with no door: " + info.noDoor(), x + 14, y + 124, 0xFFAA0000, false);
        if (info.homes() + info.noRoof() + info.noDoor() == 0) {
            g.drawString(font, "No beds found. Beds are needed!", x + 14, y + 113, 0xFFAA0000, false);
        }
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
