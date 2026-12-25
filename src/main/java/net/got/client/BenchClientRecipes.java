package net.got.client;

import net.got.GotMod;
import net.got.block.BenchKind;
import net.got.recipe.BenchRecipeBook;
import net.got.recipe.SmithingBenchRecipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RecipesReceivedEvent;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;

@EventBusSubscriber(modid = GotMod.MODID, value = Dist.CLIENT)
public final class BenchClientRecipes {

    private static final Map<BenchKind, List<RecipeHolder<SmithingBenchRecipe>>> RECIPES =
            new EnumMap<>(BenchKind.class);

    private BenchClientRecipes() {}

    @SubscribeEvent
    public static void onRecipesReceived(RecipesReceivedEvent event) {
        for (BenchKind kind : BenchKind.values())
            RECIPES.put(kind, BenchRecipeBook.sorted(event.getRecipeMap().byType(kind.recipeType())));
    }

    public static List<RecipeHolder<SmithingBenchRecipe>> get(BenchKind kind) {
        return RECIPES.getOrDefault(kind, List.of());
    }
}
