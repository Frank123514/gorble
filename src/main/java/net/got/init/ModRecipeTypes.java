package net.got.init;

import net.got.GotMod;
import net.got.recipe.OvenRecipe;
import net.got.recipe.SmithyRecipe;
import net.got.recipe.AlloyRecipe;
import net.got.recipe.SmithingBenchRecipe;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.item.crafting.RecipeType;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public class ModRecipeTypes {

    public static final DeferredRegister<RecipeType<?>> REGISTRY =
            DeferredRegister.create(Registries.RECIPE_TYPE, GotMod.MODID);

    public static final DeferredHolder<RecipeType<?>, RecipeType<OvenRecipe>> OVEN =
            REGISTRY.register("oven", () -> RecipeType.simple(GotMod.id("oven")));

    public static final DeferredHolder<RecipeType<?>, RecipeType<SmithyRecipe>> SMITHY =
            REGISTRY.register("smithy", () -> RecipeType.simple(GotMod.id("smithy")));

    public static final DeferredHolder<RecipeType<?>, RecipeType<AlloyRecipe>> ALLOY =
            REGISTRY.register("alloy", () -> RecipeType.simple(GotMod.id("alloy")));

    public static final DeferredHolder<RecipeType<?>, RecipeType<SmithingBenchRecipe>> SMITHING_BENCH =
            REGISTRY.register("smithing_bench", () -> RecipeType.simple(GotMod.id("smithing_bench")));

    public static final DeferredHolder<RecipeType<?>, RecipeType<SmithingBenchRecipe>> BOWYER_BENCH =
            REGISTRY.register("bowyer_bench", () -> RecipeType.simple(GotMod.id("bowyer_bench")));

    public static final DeferredHolder<RecipeType<?>, RecipeType<SmithingBenchRecipe>> FLETCHER_BENCH =
            REGISTRY.register("fletcher_bench", () -> RecipeType.simple(GotMod.id("fletcher_bench")));
}
