package net.got.init;

import net.got.block.BenchBlock;
import net.got.block.TableBlock;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredItem;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Tables and benches for every wood: all vanilla overworld woods plus every wood listed in
 * {@link ModBlocks#STRIPPED_LOGS}.
 *
 * Block/item/model/recipe/loot/lang JSON for these is produced by
 * {@code tools/generate_furniture_assets.py}. Re-run it after adding a new wood to
 * ModBlocks.STRIPPED_LOGS so the assets stay in step with the registry, then run
 * {@code tools/generate_furniture_connections.py} to (re)build the multipart blockstates and
 * piece models that make tables and benches connect.
 */
public final class ModFurniture {

    private ModFurniture() {}

    /** Wood names in registration (and creative tab) order. */
    public static final List<String> WOODS = new ArrayList<>();

    public static final Map<String, DeferredBlock<Block>> TABLES = new LinkedHashMap<>();
    public static final Map<String, DeferredBlock<Block>> BENCHES = new LinkedHashMap<>();
    public static final Map<String, DeferredItem<Item>> TABLE_ITEMS = new LinkedHashMap<>();
    public static final Map<String, DeferredItem<Item>> BENCH_ITEMS = new LinkedHashMap<>();

    static {
        // Vanilla overworld woods (properties copied from the matching planks, so sounds match).
        add("oak", Blocks.OAK_PLANKS);
        add("spruce", Blocks.SPRUCE_PLANKS);
        add("birch", Blocks.BIRCH_PLANKS);
        add("jungle", Blocks.JUNGLE_PLANKS);
        add("acacia", Blocks.ACACIA_PLANKS);
        add("dark_oak", Blocks.DARK_OAK_PLANKS);
        add("mangrove", Blocks.MANGROVE_PLANKS);
        add("cherry", Blocks.CHERRY_PLANKS);
        add("pale_oak", Blocks.PALE_OAK_PLANKS);

        // Mod woods. Same base properties as ModBlocks.woodBlock (a copy of oak planks).
        for (String wood : ModBlocks.STRIPPED_LOGS.keySet()) {
            add(wood, Blocks.OAK_PLANKS);
        }
    }

    private static void add(String wood, Block planks) {
        WOODS.add(wood);

        String tableName = wood + "_table";
        DeferredBlock<Block> table = ModBlocks.REGISTRY.registerBlock(tableName, TableBlock::new,
                BlockBehaviour.Properties.ofFullCopy(planks).noOcclusion());
        TABLES.put(wood, table);
        TABLE_ITEMS.put(wood, blockItem(tableName, table));

        String benchName = wood + "_bench";
        DeferredBlock<Block> bench = ModBlocks.REGISTRY.registerBlock(benchName, BenchBlock::new,
                BlockBehaviour.Properties.ofFullCopy(planks).noOcclusion());
        BENCHES.put(wood, bench);
        BENCH_ITEMS.put(wood, blockItem(benchName, bench));
    }

    private static DeferredItem<Item> blockItem(String name, DeferredBlock<Block> block) {
        return ModItems.REGISTRY.registerItem(name, prop -> new BlockItem(block.get(), prop), new Item.Properties());
    }

    /** Forces class loading so everything above is registered before the registry events fire. */
    public static void init() {}
}
