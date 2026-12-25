package net.got.menu;

import net.got.block.SmithingBenchBlockEntity;
import net.got.block.BenchKind;
import net.got.recipe.BenchRecipeBook;
import net.got.recipe.SmithingBenchRecipe;
import net.got.recipe.SmithingBenchRecipeInput;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.*;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeManager;
import net.minecraft.world.level.Level;

import java.util.ArrayList;
import java.util.List;

public class SmithingBenchMenu extends AbstractContainerMenu {

    /** 3x3 assembly grid, laid out like the vanilla crafting table. */
    public static final int GRID_COLS = 3;
    public static final int GRID_ROWS = 3;
    public static final int GRID_X    = 30;
    public static final int GRID_Y    = 17;
    public static final int OUTPUT_X  = 124;
    public static final int OUTPUT_Y  = 35;

    private static final int PLAYER_INV_START = 0;
    private static final int PLAYER_INV_END   = 36;
    private static final int PART_START       = 36;
    private static final int PART_END         = 45;
    private static final int RESULT_IDX       = 45;

    private final Container       parts;
    private final SimpleContainer resultContainer = new SimpleContainer(1);
    private final Level           level;
    private final BenchKind       kind;

    /** Client-side constructors, one per bench. */
    public SmithingBenchMenu(int windowId, Inventory playerInv) {
        this(windowId, playerInv, BenchKind.SMITHING);
    }

    public static SmithingBenchMenu bowyer(int windowId, Inventory playerInv) {
        return new SmithingBenchMenu(windowId, playerInv, BenchKind.BOWYER);
    }

    public static SmithingBenchMenu fletcher(int windowId, Inventory playerInv) {
        return new SmithingBenchMenu(windowId, playerInv, BenchKind.FLETCHER);
    }

    private SmithingBenchMenu(int windowId, Inventory playerInv, BenchKind kind) {
        this(windowId, playerInv, new SimpleContainer(SmithingBenchBlockEntity.NUM_SLOTS), kind);
    }

    /** Server-side constructor, backed by the bench block entity. */
    public SmithingBenchMenu(int windowId, Inventory playerInv, Container parts, BenchKind kind) {
        super(kind.menuType(), windowId);
        this.kind = kind;
        this.parts = parts;
        this.level = playerInv.player.level();

        checkContainerSize(parts, SmithingBenchBlockEntity.NUM_SLOTS);
        parts.startOpen(playerInv.player);

        for (int row = 0; row < 3; row++)
            for (int col = 0; col < 9; col++)
                this.addSlot(new Slot(playerInv, col + row * 9 + 9,
                        8 + col * 18, 84 + row * 18));

        for (int col = 0; col < 9; col++)
            this.addSlot(new Slot(playerInv, col, 8 + col * 18, 142));

        for (int row = 0; row < GRID_ROWS; row++)
            for (int col = 0; col < GRID_COLS; col++)
                this.addSlot(new PartSlot(parts, col + row * GRID_COLS,
                        GRID_X + col * 18, GRID_Y + row * 18));

        this.addSlot(new BenchResultSlot(resultContainer, 0, OUTPUT_X, OUTPUT_Y));

        updateResult();
    }

    private SmithingBenchRecipeInput currentInput() {
        List<ItemStack> list = new ArrayList<>(SmithingBenchBlockEntity.NUM_SLOTS);
        for (int i = 0; i < SmithingBenchBlockEntity.NUM_SLOTS; i++) list.add(parts.getItem(i));
        return new SmithingBenchRecipeInput(list);
    }

    /** Server only: find the weapon the current parts assemble into and show it in the result slot. */
    private void updateResult() {
        if (level.isClientSide()) return;

        ItemStack newResult = ItemStack.EMPTY;
        if (level instanceof ServerLevel serverLevel
                && serverLevel.recipeAccess() instanceof RecipeManager rm) {
            SmithingBenchRecipeInput input = currentInput();
            for (RecipeHolder<SmithingBenchRecipe> holder
                    : rm.recipeMap().byType(kind.recipeType())) {
                if (holder.value().matches(input, serverLevel)) {
                    newResult = holder.value().assemble(input, serverLevel.registryAccess());
                    break;
                }
            }
        }

        if (!ItemStack.matches(resultContainer.getItem(0), newResult)) {
            resultContainer.setItem(0, newResult);
        }
    }

    @Override
    public void broadcastChanges() {
        updateResult();
        super.broadcastChanges();
    }

    /** One of each part is used up per craft. */
    private void consumeParts() {
        for (int i = 0; i < SmithingBenchBlockEntity.NUM_SLOTS; i++) {
            if (!parts.getItem(i).isEmpty()) parts.removeItem(i, 1);
        }
    }

    public Container getParts() { return parts; }

    public BenchKind getKind() { return kind; }

    /**
     * Recipe book click. id = recipeIndex * 2, plus 1 for "as many as possible" (shift-click).
     * Clears the grid back to the player, then lays out the recipe if they have the parts.
     */
    @Override
    public boolean clickMenuButton(Player player, int id) {
        if (!(level instanceof ServerLevel serverLevel)
                || !(serverLevel.recipeAccess() instanceof RecipeManager rm) || id < 0) return false;
        var recipes = BenchRecipeBook.sorted(rm.recipeMap().byType(kind.recipeType()));
        if (id / 2 >= recipes.size()) return false;
        SmithingBenchRecipe recipe = recipes.get(id / 2).value();

        for (int i = 0; i < SmithingBenchBlockEntity.NUM_SLOTS; i++) {
            ItemStack old = parts.removeItemNoUpdate(i);
            if (!old.isEmpty()) player.getInventory().placeItemBackInInventory(old);
        }

        int rounds = (id & 1) == 1 ? 64 : 1;
        for (int round = 0; round < rounds; round++) {
            List<ItemStack> inventory = new ArrayList<>();
            for (int i = PLAYER_INV_START; i < PLAYER_INV_END; i++) inventory.add(this.slots.get(i).getItem());
            int[] plan = BenchRecipeBook.plan(recipe, inventory);
            if (plan == null || !fits(plan, inventory)) break;
            for (int cell = 0; cell < plan.length; cell++) {
                if (plan[cell] < 0) continue;
                ItemStack taken = this.slots.get(plan[cell]).remove(1);
                ItemStack current = parts.getItem(cell);
                if (current.isEmpty()) parts.setItem(cell, taken);
                else current.grow(1);
            }
        }
        parts.setChanged();
        broadcastChanges();
        return true;
    }

    /** True if every planned item can stack onto what is already in its grid slot. */
    private boolean fits(int[] plan, List<ItemStack> inventory) {
        for (int cell = 0; cell < plan.length; cell++) {
            if (plan[cell] < 0) continue;
            ItemStack current = parts.getItem(cell);
            if (current.isEmpty()) continue;
            if (!ItemStack.isSameItemSameComponents(current, inventory.get(plan[cell]))
                    || current.getCount() >= current.getMaxStackSize()) return false;
        }
        return true;
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        Slot slot = this.slots.get(index);
        if (!slot.hasItem()) return ItemStack.EMPTY;

        ItemStack stack = slot.getItem();
        ItemStack copy  = stack.copy();

        if (index == RESULT_IDX) {
            if (!this.moveItemStackTo(stack, PLAYER_INV_START, PLAYER_INV_END, true))
                return ItemStack.EMPTY;
        } else if (index >= PLAYER_INV_START && index < PLAYER_INV_END) {
            if (!this.moveItemStackTo(stack, PART_START, PART_END, false))
                return ItemStack.EMPTY;
        } else {
            if (!this.moveItemStackTo(stack, PLAYER_INV_START, PLAYER_INV_END, false))
                return ItemStack.EMPTY;
        }

        if (stack.isEmpty()) slot.set(ItemStack.EMPTY);
        else slot.setChanged();
        if (stack.getCount() == copy.getCount()) return ItemStack.EMPTY;
        slot.onTake(player, stack);
        return copy;
    }

    @Override public boolean stillValid(Player player) { return parts.stillValid(player); }

    @Override
    public void removed(Player player) {
        super.removed(player);
        parts.stopOpen(player);
    }

    /** A bench slot; refreshes the result preview whenever its contents change. */
    private class PartSlot extends Slot {
        PartSlot(Container c, int slot, int x, int y) { super(c, slot, x, y); }

        @Override
        public void setChanged() {
            super.setChanged();
            updateResult();
        }
    }

    /** Output slot: nothing can be placed in it, and taking from it uses up the parts. */
    private class BenchResultSlot extends Slot {
        BenchResultSlot(Container c, int slot, int x, int y) { super(c, slot, x, y); }

        @Override public boolean mayPlace(ItemStack stack) { return false; }

        @Override
        public void onTake(Player player, ItemStack stack) {
            consumeParts();
            updateResult();
            this.setChanged();
        }
    }
}
