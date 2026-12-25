package net.got.client.gui;

import net.got.client.BenchClientRecipes;
import net.got.menu.SmithingBenchMenu;
import net.got.recipe.BenchRecipeBook;
import net.got.recipe.SmithingBenchRecipe;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.RecipeHolder;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

/** Screen for all three benches, with a crafting-table style recipe book. */
public class SmithingBenchScreen extends AbstractContainerScreen<SmithingBenchMenu> {

    private static final Identifier TEXTURE =
            Identifier.fromNamespaceAndPath("got", "textures/gui/container/smithing_bench.png");
    private static final Identifier BOOK_TEXTURE =
            Identifier.withDefaultNamespace("textures/gui/recipe_book.png");

    private static final int C_TEXT = 0xFF_404040;

    private static final int BOOK_W = 147, BOOK_H = 166;
    private static final int COLS = 5, ROWS = 4, CELL = 25, PER_PAGE = COLS * ROWS;
    private static final int BTN_X = 5, BTN_Y = 34, BTN_W = 20, BTN_H = 18;

    // remembered while the game is running, like the vanilla book
    private static boolean bookOpen = false;
    private static boolean craftableOnly = false;

    private EditBox search;
    private int page = 0;
    private SmithingBenchRecipe ghost;

    public SmithingBenchScreen(SmithingBenchMenu menu, Inventory playerInv, Component title) {
        super(menu, playerInv, title);
        this.imageWidth      = 176;
        this.imageHeight     = 166;
        this.inventoryLabelY = this.imageHeight - 94;
    }

    @Override
    protected void init() {
        super.init();
        search = new EditBox(font, 0, 0, 80, 14, Component.translatable("itemGroup.search"));
        search.setMaxLength(50);
        search.setResponder(text -> page = 0);
        addRenderableWidget(search);
        layout();
    }

    private void layout() {
        this.leftPos = bookOpen
                ? (width - imageWidth - BOOK_W - 2) / 2 + BOOK_W + 2
                : (width - imageWidth) / 2;
        search.setX(bookX() + 25);
        search.setY(topPos + 13);
        search.visible = bookOpen;
        if (!bookOpen) {
            search.setFocused(false);
            setFocused(null);
        }
    }

    private int bookX() { return leftPos - BOOK_W - 2; }

    // ---- data ----

    private List<ItemStack> available() {
        List<ItemStack> list = new ArrayList<>();
        // 0-35 are the player inventory, 36-44 the bench grid
        for (int i = 0; i < 45; i++) list.add(menu.slots.get(i).getItem());
        return list;
    }

    /** Indices into the synced recipe list that pass the search box and craftable filter. */
    private List<Integer> visible() {
        List<RecipeHolder<SmithingBenchRecipe>> all = BenchClientRecipes.get(menu.getKind());
        List<ItemStack> have = available();
        String query = search.getValue().toLowerCase(Locale.ROOT);
        List<Integer> out = new ArrayList<>();
        for (int i = 0; i < all.size(); i++) {
            SmithingBenchRecipe r = all.get(i).value();
            if (!query.isEmpty()
                    && !r.getResult().getHoverName().getString().toLowerCase(Locale.ROOT).contains(query)) continue;
            if (craftableOnly && BenchRecipeBook.plan(r, have) == null) continue;
            out.add(i);
        }
        return out;
    }

    private int pages(int count) { return Math.max(1, (count + PER_PAGE - 1) / PER_PAGE); }

    // ---- rendering ----

    @Override
    protected void renderLabels(GuiGraphics g, int mouseX, int mouseY) {
        g.drawString(font, this.title,                28, 6,                     C_TEXT, false);
        g.drawString(font, this.playerInventoryTitle, 8, this.imageHeight - 94, C_TEXT, false);
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        renderBackground(g, mouseX, mouseY, partialTick);
        super.render(g, mouseX, mouseY, partialTick);
        renderGhost(g);
        renderTooltip(g, mouseX, mouseY);
        if (bookOpen) renderBookTooltip(g, mouseX, mouseY);
    }

    @Override
    protected void renderBg(GuiGraphics g, float partialTick, int mouseX, int mouseY) {
        g.blit(RenderPipelines.GUI_TEXTURED, TEXTURE,
                this.leftPos, this.topPos, 0, 0, this.imageWidth, this.imageHeight, 256, 256);

        boolean hovBtn = over(mouseX, mouseY, leftPos + BTN_X, topPos + BTN_Y, BTN_W, BTN_H);
        sprite(g, hovBtn ? "recipe_book/button_highlighted" : "recipe_book/button",
                leftPos + BTN_X, topPos + BTN_Y, BTN_W, BTN_H);

        if (bookOpen) renderBook(g, mouseX, mouseY);
    }

    private void renderBook(GuiGraphics g, int mouseX, int mouseY) {
        int x = bookX(), y = topPos;
        g.blit(RenderPipelines.GUI_TEXTURED, BOOK_TEXTURE, x, y, 1, 1, BOOK_W, BOOK_H, 256, 256);

        sprite(g, craftableOnly ? "recipe_book/filter_enabled" : "recipe_book/filter_disabled",
                x + 110, y + 12, 26, 16);

        List<RecipeHolder<SmithingBenchRecipe>> all = BenchClientRecipes.get(menu.getKind());
        List<Integer> shown = visible();
        List<ItemStack> have = available();
        page = Math.min(page, pages(shown.size()) - 1);

        for (int n = 0; n < PER_PAGE; n++) {
            int idx = page * PER_PAGE + n;
            if (idx >= shown.size()) break;
            SmithingBenchRecipe r = all.get(shown.get(idx)).value();
            int cx = x + 11 + (n % COLS) * CELL;
            int cy = y + 31 + (n / COLS) * CELL;
            sprite(g, BenchRecipeBook.plan(r, have) != null
                    ? "recipe_book/slot_craftable" : "recipe_book/slot_uncraftable", cx, cy, CELL, CELL);
            g.renderItem(r.getResult(), cx + 4, cy + 4);
        }

        int total = pages(shown.size());
        if (total > 1) {
            String label = (page + 1) + "/" + total;
            g.drawString(font, label, x + 73 - font.width(label) / 2, y + 141, 0xFF_FFFFFF, false);
            if (page > 0) sprite(g, "recipe_book/page_backward", x + 38, y + 137, 12, 17);
            if (page < total - 1) sprite(g, "recipe_book/page_forward", x + 93, y + 137, 12, 17);
        }
    }

    /** Red preview of a recipe the player can't make yet. */
    private void renderGhost(GuiGraphics g) {
        if (ghost == null) return;
        for (int i = 36; i < 45; i++) {
            if (menu.slots.get(i).hasItem()) { ghost = null; return; }
        }
        List<Optional<Ingredient>> grid = ghost.gridLayout();
        for (int i = 0; i < grid.size(); i++) {
            if (grid.get(i).isEmpty()) continue;
            ItemStack stack = grid.get(i).get().items().findFirst()
                    .map(holder -> new ItemStack(holder.value())).orElse(ItemStack.EMPTY);
            ghostItem(g, stack, SmithingBenchMenu.GRID_X + (i % 3) * 18, SmithingBenchMenu.GRID_Y + (i / 3) * 18);
        }
        ghostItem(g, ghost.getResult(), SmithingBenchMenu.OUTPUT_X, SmithingBenchMenu.OUTPUT_Y);
    }

    private void ghostItem(GuiGraphics g, ItemStack stack, int x, int y) {
        g.renderFakeItem(stack, leftPos + x, topPos + y);
        g.fill(leftPos + x, topPos + y, leftPos + x + 16, topPos + y + 16, 0x60_FF0000);
    }

    private void renderBookTooltip(GuiGraphics g, int mouseX, int mouseY) {
        int n = cellAt(mouseX, mouseY);
        if (n < 0) return;
        List<Integer> shown = visible();
        int idx = page * PER_PAGE + n;
        if (idx >= shown.size()) return;
        g.setTooltipForNextFrame(font,
                BenchClientRecipes.get(menu.getKind()).get(shown.get(idx)).value().getResult(), mouseX, mouseY);
    }

    private void sprite(GuiGraphics g, String path, int x, int y, int w, int h) {
        g.blitSprite(RenderPipelines.GUI_TEXTURED, Identifier.withDefaultNamespace(path), x, y, w, h);
    }

    // ---- input ----

    private static boolean over(double mx, double my, int x, int y, int w, int h) {
        return mx >= x && mx < x + w && my >= y && my < y + h;
    }

    private int cellAt(double mx, double my) {
        for (int n = 0; n < PER_PAGE; n++) {
            if (over(mx, my, bookX() + 11 + (n % COLS) * CELL, topPos + 31 + (n / COLS) * CELL, CELL, CELL)) return n;
        }
        return -1;
    }

    private boolean overBook(double mx, double my) {
        return bookOpen && over(mx, my, bookX(), topPos, BOOK_W, BOOK_H);
    }

    @Override
    public boolean mouseClicked(net.minecraft.client.input.MouseButtonEvent event, boolean doubleClick) {
        double mx = event.x(), my = event.y();
        if (event.button() == 0 && over(mx, my, leftPos + BTN_X, topPos + BTN_Y, BTN_W, BTN_H)) {
            bookOpen = !bookOpen;
            layout();
            return true;
        }
        if (!overBook(mx, my)) {
            search.setFocused(false);
            setFocused(null);
            return super.mouseClicked(event, doubleClick);
        }

        if (over(mx, my, search.getX(), search.getY(), search.getWidth(), search.getHeight())) {
            setFocused(search);
            search.setFocused(true);
            search.mouseClicked(event, doubleClick);
            return true;
        }
        search.setFocused(false);
        setFocused(null);
        if (event.button() != 0) return true;

        int x = bookX(), y = topPos;
        if (over(mx, my, x + 110, y + 12, 26, 16)) {
            craftableOnly = !craftableOnly;
            page = 0;
            return true;
        }
        List<Integer> shown = visible();
        if (over(mx, my, x + 38, y + 137, 12, 17) && page > 0) { page--; return true; }
        if (over(mx, my, x + 93, y + 137, 12, 17) && page < pages(shown.size()) - 1) { page++; return true; }

        int n = cellAt(mx, my);
        int idx = page * PER_PAGE + n;
        if (n >= 0 && idx < shown.size()) {
            int recipeIndex = shown.get(idx);
            SmithingBenchRecipe recipe = BenchClientRecipes.get(menu.getKind()).get(recipeIndex).value();
            ghost = BenchRecipeBook.plan(recipe, available()) == null ? recipe : null;
            minecraft.gameMode.handleInventoryButtonClick(menu.containerId,
                    recipeIndex * 2 + (event.hasShiftDown() ? 1 : 0));
        }
        return true;
    }

    /** Stops a carried stack being thrown out when released over the book. */
    @Override
    public boolean mouseReleased(net.minecraft.client.input.MouseButtonEvent event) {
        if (overBook(event.x(), event.y())) return true;
        return super.mouseReleased(event);
    }

    @Override
    public boolean keyPressed(net.minecraft.client.input.KeyEvent event) {
        // while typing, don't let the inventory key close the screen
        if (search.isFocused() && event.key() != 256) {
            search.keyPressed(event);
            return true;
        }
        return super.keyPressed(event);
    }
}
