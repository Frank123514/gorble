package net.got.block;

import net.got.init.ModBlocks;
import net.got.init.ModMenus;
import net.got.init.ModRecipeSerializers;
import net.got.init.ModRecipeTypes;
import net.got.menu.SmithingBenchMenu;
import net.got.recipe.SmithingBenchRecipe;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.block.state.BlockState;

/** The three assembly benches. They share block, block entity, menu and screen code. */
public enum BenchKind {
    SMITHING("smithing_bench"),
    BOWYER("bowyer_bench"),
    FLETCHER("fletcher_bench");

    public final String id;

    BenchKind(String id) { this.id = id; }

    public static BenchKind of(BlockState state) {
        if (state.is(ModBlocks.BOWYER_BENCH.get()))   return BOWYER;
        if (state.is(net.minecraft.world.level.block.Blocks.FLETCHING_TABLE)) return FLETCHER;
        return SMITHING;
    }

    public RecipeType<SmithingBenchRecipe> recipeType() {
        return switch (this) {
            case SMITHING -> ModRecipeTypes.SMITHING_BENCH.get();
            case BOWYER   -> ModRecipeTypes.BOWYER_BENCH.get();
            case FLETCHER -> ModRecipeTypes.FLETCHER_BENCH.get();
        };
    }

    public RecipeSerializer<SmithingBenchRecipe> serializer() {
        return switch (this) {
            case SMITHING -> ModRecipeSerializers.SMITHING_BENCH_RECIPE.get();
            case BOWYER   -> ModRecipeSerializers.BOWYER_BENCH_RECIPE.get();
            case FLETCHER -> ModRecipeSerializers.FLETCHER_BENCH_RECIPE.get();
        };
    }

    public MenuType<SmithingBenchMenu> menuType() {
        return switch (this) {
            case SMITHING -> ModMenus.SMITHING_BENCH.get();
            case BOWYER   -> ModMenus.BOWYER_BENCH.get();
            case FLETCHER -> ModMenus.FLETCHER_BENCH.get();
        };
    }
}
