package net.got.init;

import net.got.GotMod;
import net.got.block.BenchKind;
import net.got.recipe.OvenRecipe;
import net.got.recipe.SmithyRecipe;
import net.got.recipe.AlloyRecipe;
import net.got.recipe.SmithingBenchRecipe;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public class ModRecipeSerializers {

    public static final DeferredRegister<RecipeSerializer<?>> REGISTRY =
            DeferredRegister.create(Registries.RECIPE_SERIALIZER, GotMod.MODID);

    public static final DeferredHolder<RecipeSerializer<?>, OvenRecipe.Serializer> OVEN_RECIPE =
            REGISTRY.register("oven", OvenRecipe.Serializer::new);

    public static final DeferredHolder<RecipeSerializer<?>, SmithyRecipe.Serializer> SMITHY_RECIPE =
            REGISTRY.register("smithy", SmithyRecipe.Serializer::new);

    public static final DeferredHolder<RecipeSerializer<?>, AlloyRecipe.Serializer> ALLOY_RECIPE =
            REGISTRY.register("alloy", AlloyRecipe.Serializer::new);

    public static final DeferredHolder<RecipeSerializer<?>, SmithingBenchRecipe.Serializer> SMITHING_BENCH_RECIPE =
            REGISTRY.register("smithing_bench", () -> new SmithingBenchRecipe.Serializer(BenchKind.SMITHING));

    public static final DeferredHolder<RecipeSerializer<?>, SmithingBenchRecipe.Serializer> BOWYER_BENCH_RECIPE =
            REGISTRY.register("bowyer_bench", () -> new SmithingBenchRecipe.Serializer(BenchKind.BOWYER));

    public static final DeferredHolder<RecipeSerializer<?>, SmithingBenchRecipe.Serializer> FLETCHER_BENCH_RECIPE =
            REGISTRY.register("fletcher_bench", () -> new SmithingBenchRecipe.Serializer(BenchKind.FLETCHER));
}
