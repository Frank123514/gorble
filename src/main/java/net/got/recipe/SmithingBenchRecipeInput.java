package net.got.recipe;

import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeInput;

import java.util.List;

/** The parts currently laid out in the 3x3 grid of a Smithing Bench. */
public record SmithingBenchRecipeInput(List<ItemStack> parts) implements RecipeInput {

    @Override
    public ItemStack getItem(int index) {
        return parts.get(index);
    }

    @Override
    public int size() { return parts.size(); }
}
