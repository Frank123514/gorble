package net.got.compat.jei;

import mezz.jei.api.IModPlugin;
import mezz.jei.api.JeiPlugin;
import mezz.jei.api.gui.builder.IRecipeLayoutBuilder;
import mezz.jei.api.gui.builder.IRecipeSlotBuilder;
import mezz.jei.api.gui.drawable.IDrawable;
import mezz.jei.api.gui.widgets.IRecipeExtrasBuilder;
import mezz.jei.api.helpers.IGuiHelper;
import mezz.jei.api.recipe.IFocusGroup;
import mezz.jei.api.recipe.category.IRecipeCategory;
import mezz.jei.api.recipe.types.IRecipeType;
import mezz.jei.api.registration.IRecipeCatalystRegistration;
import mezz.jei.api.registration.IRecipeCategoryRegistration;
import mezz.jei.api.registration.IRecipeRegistration;
import net.got.GotMod;
import net.got.client.GotSyncedRecipes;
import net.got.init.ModRecipeTypes;
import net.got.recipe.SmithingBenchRecipe;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeType;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

@JeiPlugin
public class GotJeiPlugin implements IModPlugin {

    /** One displayed recipe: up to nine inputs (row by row) and the result. */
    public record Entry(List<Optional<Ingredient>> inputs, ItemStack output) {}

    /** single = one input slot, otherwise a 3x3 grid. */
    private record Station(String id, boolean single, String... blocks) {
        IRecipeType<Entry> type() {
            return IRecipeType.create(Identifier.fromNamespaceAndPath(GotMod.MODID, id), Entry.class);
        }
    }

    private static final Station ANVIL     = new Station("smithing_anvil", true, "smithing_anvil", "smithing_hammer");
    private static final Station CARPENTRY = new Station("carpentry_bench", true, "carpentry_bench", "smithing_hammer");
    private static final Station SMITHING  = new Station("smithing_bench", false, "smithing_bench");
    private static final Station BOWYER    = new Station("bowyer_bench", false, "bowyer_bench");
    private static final Station FLETCHER  = new Station("fletcher_bench", false);
    private static final Station FORGE     = new Station("alloy", false, "forge");
    private static final Station OVEN      = new Station("oven", false, "oven");

    private static final List<Station> STATIONS =
            List.of(ANVIL, CARPENTRY, SMITHING, BOWYER, FLETCHER, FORGE, OVEN);

    @Override
    public Identifier getPluginUid() {
        return Identifier.fromNamespaceAndPath(GotMod.MODID, "jei_plugin");
    }

    private static Item item(String id) {
        return BuiltInRegistries.ITEM.getValue(Identifier.fromNamespaceAndPath(GotMod.MODID, id));
    }

    private static List<Item> stationItems(Station station) {
        if (station == FLETCHER) return List.of(Items.FLETCHING_TABLE);
        List<Item> items = new ArrayList<>();
        for (String id : station.blocks()) {
            Item item = item(id);
            if (item != Items.AIR) items.add(item);
        }
        return items;
    }

    /** False for the carpentry bench if it has not been added to the mod. */
    private static boolean exists(Station station) {
        return station == FLETCHER || item(station.blocks()[0]) != Items.AIR;
    }

    @Override
    public void registerCategories(IRecipeCategoryRegistration registration) {
        IGuiHelper gui = registration.getJeiHelpers().getGuiHelper();
        for (Station station : STATIONS) {
            if (exists(station)) {
                registration.addRecipeCategories(new Category(station, gui.createDrawableItemLike(stationItems(station).get(0))));
            }
        }
    }

    @Override
    public void registerRecipes(IRecipeRegistration registration) {
        var map = GotSyncedRecipes.get();

        List<Entry> anvil = new ArrayList<>();
        List<Entry> carpentry = new ArrayList<>();
        for (var holder : map.byType(ModRecipeTypes.SMITHY.get())) {
            boolean wood = holder.id().identifier().getPath().startsWith("carpentry/");
            (wood ? carpentry : anvil).add(new Entry(
                    List.of(Optional.of(holder.value().getIngredient())), holder.value().getResult()));
        }
        registration.addRecipes(ANVIL.type(), anvil);
        if (exists(CARPENTRY)) registration.addRecipes(CARPENTRY.type(), carpentry);

        addBench(registration, SMITHING, ModRecipeTypes.SMITHING_BENCH.get());
        addBench(registration, BOWYER, ModRecipeTypes.BOWYER_BENCH.get());
        addBench(registration, FLETCHER, ModRecipeTypes.FLETCHER_BENCH.get());

        List<Entry> alloys = new ArrayList<>();
        for (var holder : map.byType(ModRecipeTypes.ALLOY.get())) {
            var recipe = holder.value();
            Optional<Ingredient> a = Optional.of(recipe.getIngredientA());
            alloys.add(new Entry(List.of(a, a, Optional.empty(), a, Optional.of(recipe.getIngredientB())),
                    recipe.getResult()));
        }
        registration.addRecipes(FORGE.type(), alloys);

        List<Entry> baked = new ArrayList<>();
        for (var holder : map.byType(ModRecipeTypes.OVEN.get())) {
            var pattern = holder.value().getPattern();
            List<Optional<Ingredient>> grid = new ArrayList<>();
            for (int y = 0; y < 3; y++) {
                for (int x = 0; x < 3; x++) {
                    grid.add(x < pattern.width() && y < pattern.height()
                            ? pattern.ingredients().get(x + y * pattern.width())
                            : Optional.empty());
                }
            }
            baked.add(new Entry(grid, holder.value().getResult()));
        }
        registration.addRecipes(OVEN.type(), baked);
    }

    private static void addBench(IRecipeRegistration registration, Station station,
                                 RecipeType<SmithingBenchRecipe> type) {
        List<Entry> entries = new ArrayList<>();
        for (RecipeHolder<SmithingBenchRecipe> holder : GotSyncedRecipes.get().byType(type)) {
            entries.add(new Entry(holder.value().gridLayout(), holder.value().getResult()));
        }
        registration.addRecipes(station.type(), entries);
    }

    @Override
    public void registerRecipeCatalysts(IRecipeCatalystRegistration registration) {
        for (Station station : STATIONS) {
            if (!exists(station)) continue;
            for (Item item : stationItems(station)) {
                registration.addCraftingStation(station.type(), item);
            }
        }
    }

    private record Category(Station station, IDrawable icon) implements IRecipeCategory<Entry> {

        @Override
        public IRecipeType<Entry> getRecipeType() {
            return station.type();
        }

        @Override
        public Component getTitle() {
            return Component.translatable("jei.got." + station.id());
        }

        @Override
        public int getWidth() {
            return station.single() ? 82 : 116;
        }

        @Override
        public int getHeight() {
            return station.single() ? 30 : 54;
        }

        @Override
        public IDrawable getIcon() {
            return icon;
        }

        @Override
        public void setRecipe(IRecipeLayoutBuilder builder, Entry recipe, IFocusGroup focuses) {
            int slots = station.single() ? 1 : 9;
            int top = station.single() ? 7 : 1;
            for (int i = 0; i < slots; i++) {
                IRecipeSlotBuilder slot = builder.addInputSlot(1 + (i % 3) * 18, top + (i / 3) * 18)
                        .setStandardSlotBackground();
                if (i < recipe.inputs().size()) recipe.inputs().get(i).ifPresent(slot::add);
            }
            builder.addOutputSlot(station.single() ? 61 : 95, station.single() ? 7 : 19)
                    .setOutputSlotBackground()
                    .add(recipe.output());
        }

        @Override
        public void createRecipeExtras(IRecipeExtrasBuilder builder, Entry recipe, IFocusGroup focuses) {
            builder.addRecipeArrow().setPosition(station.single() ? 26 : 60, station.single() ? 7 : 19);
        }
    }
}
