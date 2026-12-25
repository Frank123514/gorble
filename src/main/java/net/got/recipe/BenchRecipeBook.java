package net.got.recipe;

import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.RecipeHolder;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;

/** Logic shared by the server menu and the client recipe book. */
public final class BenchRecipeBook {

    private BenchRecipeBook() {}

    /** Same order on both sides, so a button id can name a recipe. */
    public static List<RecipeHolder<SmithingBenchRecipe>> sorted(Collection<RecipeHolder<SmithingBenchRecipe>> in) {
        List<RecipeHolder<SmithingBenchRecipe>> list = new ArrayList<>(in);
        list.sort(Comparator.comparing(h -> h.id().toString()));
        return list;
    }

    /**
     * For each grid slot, the index in {@code available} that supplies it (-1 for an empty cell),
     * or null if the recipe can't be made from these stacks.
     */
    public static int[] plan(SmithingBenchRecipe recipe, List<ItemStack> available) {
        List<Optional<Ingredient>> grid = recipe.gridLayout();
        int[] used = new int[available.size()];
        int[] plan = new int[grid.size()];
        for (int c = 0; c < grid.size(); c++) {
            plan[c] = -1;
            if (grid.get(c).isEmpty()) continue;
            for (int i = 0; i < available.size(); i++) {
                ItemStack s = available.get(i);
                if (!s.isEmpty() && used[i] < s.getCount() && grid.get(c).get().test(s)) {
                    used[i]++;
                    plan[c] = i;
                    break;
                }
            }
            if (plan[c] < 0) return null;
        }
        return plan;
    }
}
