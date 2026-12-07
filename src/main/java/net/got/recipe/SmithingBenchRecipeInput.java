package net.got.recipe;

import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeInput;

import java.util.List;

/** The (up to four) parts currently laid out on a Smithing Bench. */
public record SmithingBenchRecipeInput(List<ItemStack> parts) implements RecipeInput {

    @Override
    public ItemStack getItem(int index) {
        return parts.get(index);
    }

    @Override
    public int size() { return parts.size(); }
}
