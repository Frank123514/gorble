package net.got.recipe;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.got.block.BenchKind;
import net.minecraft.core.HolderLookup;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.*;
import net.minecraft.world.level.Level;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Weapon assembly recipe for the Smithing Bench's 3x3 grid. Two forms:
 *
 * <p><b>Shapeless</b> ("ingredients"): 1-9 parts in any slot, any order. The bench must
 * hold exactly these parts and nothing else.
 *
 * <pre>{ "type": "got:smithing_bench", "ingredients": ["got:a", "got:b"], "result": {...} }</pre>
 *
 * <p><b>Positional</b> ("pattern" + "key"): works like a vanilla shaped recipe, so the parts
 * must sit in the stated arrangement. The arrangement may be anywhere in the grid, and may
 * be mirrored. A space in the pattern is an empty slot.
 *
 * <pre>{ "type": "got:smithing_bench", "pattern": [" H", "S "],
 *        "key": { "H": "got:iron_spear_head", "S": "got:shaft" }, "result": {...} }</pre>
 *
 * One of each part is consumed per craft.
 */
public class SmithingBenchRecipe implements Recipe<SmithingBenchRecipeInput> {

    public static final int GRID = 3;

    private final BenchKind               kind;
    private final List<Ingredient>        ingredients; // shapeless form; empty when positional
    private final List<String>            pattern;     // positional form; empty when shapeless
    private final Map<String, Ingredient> key;
    private final ItemStack               result;

    // Derived from pattern/key.
    private final int                        width;
    private final int                        height;
    private final List<Optional<Ingredient>> cells;
    private final String                     error;    // non-null if the definition is invalid

    public SmithingBenchRecipe(BenchKind kind, List<Ingredient> ingredients, List<String> pattern,
                               Map<String, Ingredient> key, ItemStack result) {
        this.kind        = kind;
        this.ingredients = ingredients;
        this.pattern     = pattern;
        this.key         = key;
        this.result      = result;

        String err = null;
        int w = 0, h = 0;
        List<Optional<Ingredient>> cs = new ArrayList<>();

        if (!pattern.isEmpty()) {
            if (!ingredients.isEmpty()) {
                err = "Smithing bench recipe can't have both 'ingredients' and 'pattern'";
            } else if (pattern.size() > GRID) {
                err = "Smithing bench pattern has more than " + GRID + " rows";
            } else {
                h = pattern.size();
                w = pattern.get(0).length();
                if (w < 1 || w > GRID) err = "Smithing bench pattern rows must be 1-" + GRID + " wide";
                boolean any = false;
                for (String row : pattern) {
                    if (err != null) break;
                    if (row.length() != w) { err = "Smithing bench pattern rows must all be the same width"; break; }
                    for (int i = 0; i < row.length(); i++) {
                        char c = row.charAt(i);
                        if (c == ' ') { cs.add(Optional.empty()); continue; }
                        Ingredient ing = key.get(String.valueOf(c));
                        if (ing == null) { err = "Smithing bench pattern uses '" + c + "' which isn't in 'key'"; break; }
                        cs.add(Optional.of(ing));
                        any = true;
                    }
                }
                if (err == null && !any) err = "Smithing bench pattern is empty";
            }
        } else if (ingredients.isEmpty()) {
            err = "Smithing bench recipe needs 'ingredients' or 'pattern'";
        }
        for (String k : key.keySet()) {
            if (err == null && (k.length() != 1 || k.equals(" ")))
                err = "Smithing bench key '" + k + "' must be a single non-space character";
        }

        this.width  = w;
        this.height = h;
        this.cells  = cs;
        this.error  = err;
    }

    private boolean isPositional() { return !pattern.isEmpty(); }

    public List<Ingredient> getIngredients() {
        if (!isPositional()) return ingredients;
        List<Ingredient> list = new ArrayList<>();
        for (Optional<Ingredient> c : cells) c.ifPresent(list::add);
        return list;
    }

    public ItemStack getResult() { return result; }

    /** What goes in each of the 9 grid slots when the recipe book lays this recipe out. */
    public List<Optional<Ingredient>> gridLayout() {
        List<Optional<Ingredient>> grid = new ArrayList<>();
        for (int i = 0; i < GRID * GRID; i++) grid.add(Optional.empty());
        if (isPositional()) {
            for (int y = 0; y < height; y++)
                for (int x = 0; x < width; x++)
                    grid.set(x + y * GRID, cells.get(x + y * width));
        } else {
            for (int i = 0; i < ingredients.size(); i++) grid.set(i, Optional.of(ingredients.get(i)));
        }
        return grid;
    }

    @Override
    public boolean matches(SmithingBenchRecipeInput input, Level level) {
        return isPositional() ? matchesPositional(input) : matchesShapeless(input);
    }

    // ---- shapeless ----

    private boolean matchesShapeless(SmithingBenchRecipeInput input) {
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

    // ---- positional ----

    private boolean matchesPositional(SmithingBenchRecipeInput input) {
        if (input.size() != GRID * GRID) return false;
        for (int oy = 0; oy <= GRID - height; oy++)
            for (int ox = 0; ox <= GRID - width; ox++)
                if (matchesAt(input, ox, oy, false) || matchesAt(input, ox, oy, true)) return true;
        return false;
    }

    /** Does the pattern, placed with its top-left at (ox, oy), account for the whole grid? */
    private boolean matchesAt(SmithingBenchRecipeInput input, int ox, int oy, boolean mirrored) {
        for (int gy = 0; gy < GRID; gy++) {
            for (int gx = 0; gx < GRID; gx++) {
                ItemStack stack = input.getItem(gx + gy * GRID);
                int px = gx - ox, py = gy - oy;
                Optional<Ingredient> need = (px >= 0 && px < width && py >= 0 && py < height)
                        ? cells.get((mirrored ? width - 1 - px : px) + py * width)
                        : Optional.empty();
                if (need.isEmpty()) {
                    if (!stack.isEmpty()) return false;
                } else if (stack.isEmpty() || !need.get().test(stack)) {
                    return false;
                }
            }
        }
        return true;
    }

    @Override
    public ItemStack assemble(SmithingBenchRecipeInput input, HolderLookup.Provider registries) {
        return result.copy();
    }

    @Override
    public PlacementInfo placementInfo() {
        List<Optional<Ingredient>> list = new ArrayList<>();
        if (isPositional()) list.addAll(cells);
        else for (Ingredient ing : ingredients) list.add(Optional.of(ing));
        return PlacementInfo.createFromOptionals(list);
    }

    @Override
    public RecipeBookCategory recipeBookCategory() {
        return RecipeBookCategories.FURNACE_MISC;
    }

    @Override
    public RecipeSerializer<SmithingBenchRecipe> getSerializer() {
        return kind.serializer();
    }

    @Override
    public RecipeType<SmithingBenchRecipe> getType() {
        return kind.recipeType();
    }

    private static DataResult<SmithingBenchRecipe> validate(SmithingBenchRecipe r) {
        return r.error == null ? DataResult.success(r) : DataResult.error(() -> r.error);
    }

    public static class Serializer implements RecipeSerializer<SmithingBenchRecipe> {

        private final MapCodec<SmithingBenchRecipe> codec;
        private final StreamCodec<RegistryFriendlyByteBuf, SmithingBenchRecipe> streamCodec;

        public Serializer(BenchKind kind) {
        this.codec =
                RecordCodecBuilder.<SmithingBenchRecipe>mapCodec(inst -> inst.group(
                        Ingredient.CODEC.listOf(1, 9)
                                .optionalFieldOf("ingredients", List.of())
                                .forGetter(r -> r.ingredients),
                        Codec.STRING.listOf()
                                .optionalFieldOf("pattern", List.of())
                                .forGetter(r -> r.pattern),
                        Codec.unboundedMap(Codec.STRING, Ingredient.CODEC)
                                .optionalFieldOf("key", Map.of())
                                .forGetter(r -> r.key),
                        ItemStack.STRICT_CODEC
                                .fieldOf("result")
                                .forGetter(r -> r.result)
                ).apply(inst, (i, p, k, r) -> new SmithingBenchRecipe(kind, i, p, k, r)))
                        .validate(SmithingBenchRecipe::validate);

        this.streamCodec =
                StreamCodec.composite(
                        Ingredient.CONTENTS_STREAM_CODEC.apply(ByteBufCodecs.list()), r -> r.ingredients,
                        ByteBufCodecs.STRING_UTF8.apply(ByteBufCodecs.list()),         r -> r.pattern,
                        ByteBufCodecs.<RegistryFriendlyByteBuf, String, Ingredient, Map<String, Ingredient>>map(
                                HashMap::new, ByteBufCodecs.STRING_UTF8, Ingredient.CONTENTS_STREAM_CODEC),
                                                                                       r -> r.key,
                        ItemStack.STREAM_CODEC,                                        r -> r.result,
                        (i, p, k, r) -> new SmithingBenchRecipe(kind, i, p, k, r)
                );
        }

        @Override
        public MapCodec<SmithingBenchRecipe> codec() { return codec; }

        @Override
        public StreamCodec<RegistryFriendlyByteBuf, SmithingBenchRecipe> streamCodec() {
            return streamCodec;
        }
    }
}
