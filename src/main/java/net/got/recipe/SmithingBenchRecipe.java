package net.got.recipe;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.got.init.ModRecipeSerializers;
import net.got.init.ModRecipeTypes;
import net.minecraft.core.HolderLookup;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.*;
import net.minecraft.world.level.Level;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Weapon assembly recipe for the Smithing Bench.
 *
 * Takes 1-4 smithed parts (blade, crossguard, hilt, pommel, ...). The parts can sit in
 * any of the bench slots, in any order, but the bench must hold exactly these parts
 * and nothing else. One of each part is consumed per craft.
 */
public class SmithingBenchRecipe implements Recipe<SmithingBenchRecipeInput> {

    private final List<Ingredient> ingredients;
    private final ItemStack        result;

    public SmithingBenchRecipe(List<Ingredient> ingredients, ItemStack result) {
        this.ingredients = ingredients;
        this.result      = result;
    }

    public List<Ingredient> getIngredients() { return ingredients; }
    public ItemStack        getResult()      { return result; }

    @Override
    public boolean matches(SmithingBenchRecipeInput input, Level level) {
        List<ItemStack> parts = new ArrayList<>();
        for (int i = 0; i < input.size(); i++) {
            ItemStack s = input.getItem(i);
            if (!s.isEmpty()) parts.add(s);
        }
        if (parts.size() != ingredients.size()) return false;
        return assign(0, parts, new boolean[parts.size()]);
    }

    /** Order-insensitive matching: every ingredient must claim a different stack. */
    private boolean assign(int ingredientIdx, List<ItemStack> parts, boolean[] used) {
        if (ingredientIdx == ingredients.size()) return true;
        for (int i = 0; i < parts.size(); i++) {
            if (!used[i] && ingredients.get(ingredientIdx).test(parts.get(i))) {
                used[i] = true;
                if (assign(ingredientIdx + 1, parts, used)) return true;
                used[i] = false;
            }
        }
        return false;
    }

    @Override
    public ItemStack assemble(SmithingBenchRecipeInput input, HolderLookup.Provider registries) {
        return result.copy();
    }

    @Override
    public PlacementInfo placementInfo() {
        List<Optional<Ingredient>> list = new ArrayList<>();
        for (Ingredient ing : ingredients) list.add(Optional.of(ing));
        return PlacementInfo.createFromOptionals(list);
    }

    @Override
    public RecipeBookCategory recipeBookCategory() {
        return RecipeBookCategories.FURNACE_MISC;
    }

    @Override
    public RecipeSerializer<SmithingBenchRecipe> getSerializer() {
        return ModRecipeSerializers.SMITHING_BENCH_RECIPE.get();
    }

    @Override
    public RecipeType<SmithingBenchRecipe> getType() {
        return ModRecipeTypes.SMITHING_BENCH.get();
    }

    public static class Serializer implements RecipeSerializer<SmithingBenchRecipe> {

        public static final MapCodec<SmithingBenchRecipe> CODEC =
                RecordCodecBuilder.mapCodec(inst -> inst.group(
                        Ingredient.CODEC.listOf(1, 4)
                                .fieldOf("ingredients")
                                .forGetter(r -> r.ingredients),
                        ItemStack.STRICT_CODEC
                                .fieldOf("result")
                                .forGetter(r -> r.result)
                ).apply(inst, SmithingBenchRecipe::new));

        public static final StreamCodec<RegistryFriendlyByteBuf, SmithingBenchRecipe> STREAM_CODEC =
                StreamCodec.composite(
                        Ingredient.CONTENTS_STREAM_CODEC.apply(ByteBufCodecs.list()), r -> r.ingredients,
                        ItemStack.STREAM_CODEC,                                       r -> r.result,
                        SmithingBenchRecipe::new
                );

        @Override
        public MapCodec<SmithingBenchRecipe> codec() { return CODEC; }

        @Override
        public StreamCodec<RegistryFriendlyByteBuf, SmithingBenchRecipe> streamCodec() {
            return STREAM_CODEC;
        }
    }
}
