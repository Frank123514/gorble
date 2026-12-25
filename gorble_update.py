#!/usr/bin/env python3
"""Run from the project root: python gorble_update.py  (safe to run twice)."""
from pathlib import Path

if not Path("src/main/java/net/got").is_dir():
    raise SystemExit("Run this from the project root (the folder with build.gradle).")

# ==================== fix_shafts ====================
FIX_SHAFTS = r"""
import json
from pathlib import Path

MAIN = Path("src/main")
DATA = MAIN / "resources/data/got"
ASSETS = MAIN / "resources/assets/got"
RECIPES = DATA / "recipe"
BENCH = RECIPES / "smithing_bench"

if not BENCH.is_dir():
    raise SystemExit("Run this from the project root (the folder with build.gradle).")

def read(path):
    return path.read_text(encoding="utf-8")

def write(path, text):
    path.write_text(text, encoding="utf-8", newline="\n")
    print("updated", path)

def save(path, data):
    write(path, json.dumps(data, indent=2) + "\n")

# weapon -> (head name, handle parts from top to bottom)
LAYOUT = {
    "hand_axe":   ("short_axe_head",  ["long_hilt"]),
    "battle_axe": ("battle_axe_head", ["long_hilt", "hilt"]),
    "longaxe":    ("long_axe_head",   ["shaft"]),
    "spear":      ("spear_head",      ["shaft"]),
    "pike":       ("pike_head",       ["shaft", "shaft"]),
    "halberd":    ("halberd_head",    ["shaft"]),
    "poleaxe":    ("poleaxe_head",    ["shaft"]),
}
SYMBOL = {"shaft": "S", "long_hilt": "L", "hilt": "I"}

for metal in ("bronze", "iron", "steel"):
    for weapon, (head, parts) in LAYOUT.items():
        path = BENCH / f"{metal}_{weapon}.json"
        if not path.exists():
            print("MISSING", path)
            continue
        recipe = json.loads(read(path))
        recipe["pattern"] = ["H"] + [SYMBOL[p] for p in parts]
        recipe["key"] = {"H": f"got:{metal}_{head}"}
        recipe["key"].update({SYMBOL[p]: f"got:{p}" for p in parts})
        save(path, recipe)

# Stone hand axe follows the hand axe rule.
for name, item in (("stone_hand_axe", "got:long_hilt"),):
    path = RECIPES / f"{name}.json"
    recipe = json.loads(read(path))
    recipe["key"]["S"] = item
    save(path, recipe)

# Every other use of the spear shaft (recipes + unlock advancements)
(RECIPES / "spear_shaft.json").unlink(missing_ok=True)
for path in DATA.rglob("*.json"):
    text = read(path)
    if "got:spear_shaft" in text:
        write(path, text.replace("got:spear_shaft", "got:shaft"))

# Remove the item itself: registration, creative tab, lang, assets
for path, needle in (
    (MAIN / "java/net/got/init/ModItems.java", 'simple("spear_shaft")'),
    (MAIN / "java/net/got/init/ModTabs.java", "ModItems.SPEAR_SHAFT.get()"),
    (ASSETS / "lang/en_us.json", '"item.got.spear_shaft"'),
):
    lines = read(path).splitlines(keepends=True)
    kept = [line for line in lines if needle not in line]
    if len(kept) != len(lines):
        write(path, "".join(kept))

for rel in ("items/spear_shaft.json", "models/item/spear_shaft.json", "textures/item/spear_shaft.png"):
    (ASSETS / rel).unlink(missing_ok=True)
"""

# ==================== add_carpenter ====================
ADD_CARPENTER = r"""
import json
from pathlib import Path

MAIN = Path("src/main")
J = MAIN / "java/net/got"
ASSETS = MAIN / "resources/assets/got"
DATA = MAIN / "resources/data/got"
if not J.is_dir():
    raise SystemExit("Run this from the project root (the folder with build.gradle).")

pending = {}  # nothing is written until every patch has matched

def patch(rel, old, new, count=1):
    path = J / rel
    text = pending.get(path) or path.read_text(encoding="utf-8").replace("\r\n", "\n")
    if new not in text:
        if text.count(old) < 1:
            raise SystemExit(f"Could not find this in {path}, nothing changed:\n{old}")
        text = text.replace(old, new, count)
    pending[path] = text

def save(path, data):
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_text(json.dumps(data, indent=2) + "\n", encoding="utf-8")

# ---------------- block (same GUI, block entity and HUD as the anvil) ----------------
patch("init/ModBlocks.java",
      '    public static final DeferredBlock<Block> SMITHING_BENCH =',
      '''    public static final DeferredBlock<Block> CARPENTRY_BENCH = REGISTRY.registerBlock("carpentry_bench",
            net.got.block.CarpentryBenchBlock::new,
            BlockBehaviour.Properties.ofFullCopy(Blocks.CRAFTING_TABLE).noOcclusion());

    public static final DeferredBlock<Block> SMITHING_BENCH =''')
patch("init/ModItems.java",
      'SMITHING_ANVIL = block(ModBlocks.SMITHING_ANVIL);',
      'SMITHING_ANVIL = block(ModBlocks.SMITHING_ANVIL);\n    public static final DeferredItem<Item> CARPENTRY_BENCH = block(ModBlocks.CARPENTRY_BENCH);')
patch("init/ModBlockEntities.java",
      'Set.of(ModBlocks.SMITHING_ANVIL.get())',
      'Set.of(ModBlocks.SMITHING_ANVIL.get(), ModBlocks.CARPENTRY_BENCH.get())')
patch("init/ModTabs.java",
      'safeAccept(output, ModBlocks.SMITHING_ANVIL.get());',
      'safeAccept(output, ModBlocks.SMITHING_ANVIL.get());\n                        safeAccept(output, ModBlocks.CARPENTRY_BENCH.get());')

BE = "block/SmithingAnvilBlockEntity.java"
patch(BE, 'return stack.has(ModDataComponents.HOT.get());',
      'return isCarpentry()\n                    ? stack.is(net.minecraft.tags.ItemTags.PLANKS)\n                    : stack.has(ModDataComponents.HOT.get());')
patch(BE, 'public int getMaxStackSize() { return 1; }',
      'public int getMaxStackSize() { return isCarpentry() ? 64 : 1; }\n\n'
      '    private boolean isCarpentry() {\n        return getBlockState().getBlock() instanceof CarpentryBenchBlock;\n    }')
patch(BE, 'Component.translatable("container.got.smithing_anvil")',
      'Component.translatable(isCarpentry()\n                ? "container.got.carpentry_bench" : "container.got.smithing_anvil")')

MENU = "menu/SmithingAnvilMenu.java"
patch(MENU, 'return stack.has(ModDataComponents.HOT.get());\n        }',
      'return (stack.has(ModDataComponents.HOT.get()) || stack.is(net.minecraft.tags.ItemTags.PLANKS))\n'
      '                    && container.canPlaceItem(getContainerSlot(), stack);\n        }')
patch(MENU, '@Override public int getMaxStackSize() { return 1; }', '@Override public int getMaxStackSize() { return 64; }')
patch(MENU, '@Override public int getMaxStackSize(ItemStack stack) { return 1; }',
      '@Override public int getMaxStackSize(ItemStack stack) {\n'
      '            return stack.is(net.minecraft.tags.ItemTags.PLANKS) ? 64 : 1;\n        }')

ANVIL = "block/SmithingAnvilBlock.java"
for metal, wood in (("ANVIL_USE", "WOOD_PLACE"), ("ANVIL_LAND", "WOOD_HIT")):
    patch(ANVIL, f"pos, SoundEvents.{metal},",
          f"pos, level.getBlockState(pos).getBlock() instanceof CarpentryBenchBlock\n"
          f"                ? SoundEvents.{wood} : SoundEvents.{metal},", count=-1)

# ---------------- carpenter NPC ----------------
OCC = "event/entity/npc/data/NpcOccupation.java"
patch(OCC, '    FARMER    ("farmer",', '    CARPENTER ("carpenter",  "Carpenter", true),\n    FARMER    ("farmer",')
patch(OCC, '|| this == BOWYER || this == FLETCHER;', '|| this == BOWYER || this == FLETCHER || this == CARPENTER;', count=-1)
patch(OCC, 'SMITH, BOWYER, FLETCHER, FARMER,', 'SMITH, BOWYER, FLETCHER, CARPENTER, FARMER,')

TRADES = "event/entity/npc/data/NpcTrades.java"
patch(TRADES, 'case BOWYER  -> BOWYER_BUY;', 'case BOWYER  -> BOWYER_BUY;\n            case CARPENTER -> CARPENTER_BUY;')
patch(TRADES, 'case BOWYER  -> BOWYER_SELL;', 'case BOWYER  -> BOWYER_SELL;\n            case CARPENTER -> CARPENTER_SELL;')
patch(TRADES, '    private static final List<BuyOffer> BOWYER_BUY', '''    private static final List<BuyOffer> CARPENTER_BUY = List.of(
        new BuyOffer(Coin.PENNY, 3, net.got.init.ModItems.SHAFT.get(),       4),
        new BuyOffer(Coin.GROAT, 1, net.got.init.ModItems.HILT.get(),        1),
        new BuyOffer(Coin.GROAT, 2, net.got.init.ModItems.LONG_HILT.get(),   1),
        new BuyOffer(Coin.STAG,  1, net.got.init.ModItems.ROUND_BOARD.get(), 1)
    );
    private static final List<SellOffer> CARPENTER_SELL = List.of(
        new SellOffer(Items.OAK_LOG,    16, Coin.GROAT, 1),
        new SellOffer(Items.SPRUCE_LOG, 16, Coin.GROAT, 1)
    );

    private static final List<BuyOffer> BOWYER_BUY''')

TALK = "event/entity/npc/NpcDialogue.java"
patch(TALK, '    private static final List<String> TRADER_FLETCHER_GREETINGS', '''    private static final List<String> TRADER_CARPENTER_GREETINGS = List.of(
            "Good day. Measure twice, cut once.",
            "Well met. Need a hilt, a shaft, a good board?"
    );

    private static final List<String> TRADER_FLETCHER_GREETINGS''')
patch(TALK, 'case FLETCHER -> pick(', 'case CARPENTER -> pick(TRADER_CARPENTER_GREETINGS, rand);\n            case FLETCHER -> pick(')

patch("worldgen/StructureNpcSpawner.java", '            new Rule("fletcher",',
      '            new Rule("carpenter",      List.of(RoleEntry.indoor(NpcOccupation.CARPENTER))),\n            new Rule("fletcher",')

# ---------------- write Java ----------------
for path, text in pending.items():
    path.write_text(text, encoding="utf-8", newline="\n")
(J / "block/CarpentryBenchBlock.java").write_text('''package net.got.block;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/** Works like the smithing anvil, but takes planks. */
public class CarpentryBenchBlock extends SmithingAnvilBlock {

    public static final MapCodec<SmithingAnvilBlock> CARPENTRY_CODEC = simpleCodec(CarpentryBenchBlock::new);

    private static final VoxelShape SHAPE = Shapes.or(
            Block.box(0, 12, 0, 16, 16, 16),
            Block.box(1, 0, 1, 4, 12, 4),
            Block.box(12, 0, 1, 15, 12, 4),
            Block.box(1, 0, 12, 4, 12, 15),
            Block.box(12, 0, 12, 15, 12, 15));

    public CarpentryBenchBlock(Properties props) {
        super(props);
    }

    @Override
    public MapCodec<SmithingAnvilBlock> codec() {
        return CARPENTRY_CODEC;
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPE;
    }
}
''', encoding="utf-8")

# ---------------- assets ----------------
def box(a, b, tex):
    faces = {f: {"texture": tex} for f in ("north", "south", "east", "west", "up", "down")}
    return {"from": a, "to": b, "faces": faces}

save(ASSETS / "models/block/carpentry_bench.json", {
    "parent": "minecraft:block/block",
    "textures": {"top": "minecraft:block/oak_planks", "leg": "minecraft:block/stripped_oak_log",
                 "particle": "minecraft:block/oak_planks"},
    "elements": [box([0, 12, 0], [16, 16, 16], "#top")] +
                [box([x, 0, z], [x + 3, 12, z + 3], "#leg") for x in (1, 12) for z in (1, 12)]})
save(ASSETS / "blockstates/carpentry_bench.json", {"variants": {
    f"facing={d}": {"model": "got:block/carpentry_bench", "y": y}
    for d, y in (("north", 0), ("east", 90), ("south", 180), ("west", 270))}})
save(ASSETS / "models/item/carpentry_bench.json", {"parent": "got:block/carpentry_bench"})
save(ASSETS / "items/carpentry_bench.json",
     {"model": {"type": "minecraft:model", "model": "got:item/carpentry_bench"}})

lang_path = ASSETS / "lang/en_us.json"
lang = json.loads(lang_path.read_text(encoding="utf-8"))
for key in ("block.got.carpentry_bench", "item.got.carpentry_bench", "container.got.carpentry_bench"):
    lang[key] = "Carpentry Bench"
lang["got.occupation.carpenter"] = "Carpenter"
lang_path.write_text(json.dumps(lang, indent=2, ensure_ascii=False) + "\n", encoding="utf-8")

# ---------------- data ----------------
save(DATA / "loot_table/blocks/carpentry_bench.json", {"type": "minecraft:block", "pools": [{
    "rolls": 1, "conditions": [{"condition": "minecraft:survives_explosion"}],
    "entries": [{"type": "minecraft:item", "name": "got:carpentry_bench"}]}]})

tag = MAIN / "resources/data/minecraft/tags/block/mineable/axe.json"
values = json.loads(tag.read_text(encoding="utf-8"))
if "got:carpentry_bench" not in values["values"]:
    values["values"].append("got:carpentry_bench")
    save(tag, values)

save(DATA / "recipe/carpentry_bench.json", {
    "type": "minecraft:crafting_shaped", "category": "misc", "pattern": ["SS", "PP", "PP"],
    "key": {"S": "minecraft:stick", "P": "#minecraft:planks"},
    "result": {"id": "got:carpentry_bench", "count": 1}})

for item, count in (("shaft", 4), ("hilt", 1), ("long_hilt", 1),
                    ("round_board", 1), ("heater_board", 1), ("kite_board", 1)):
    save(DATA / f"recipe/carpentry/{item}.json", {
        "type": "got:smithy", "ingredient": "#minecraft:planks",
        "result": {"id": f"got:{item}", "count": count}})

# Old crafting table recipes are replaced by the bench
for name in ("shaft", "round_board", "heater_board", "kite_board"):
    (DATA / f"recipe/{name}.json").unlink(missing_ok=True)
    for adv in (DATA / "advancement").rglob(f"{name}.json"):
        if f"got:{name}" in adv.read_text(encoding="utf-8"):
            adv.unlink()
"""

# ==================== fix_daggers ====================
FIX_DAGGERS = r"""
import json
from pathlib import Path

RECIPES = Path("src/main/resources/data/got/recipe")
if not RECIPES.is_dir():
    raise SystemExit("Run this from the project root (the folder with build.gradle).")

for path in sorted(RECIPES.rglob("*dagger*.json")):
    recipe = json.loads(path.read_text(encoding="utf-8"))
    result = recipe.get("result", {}).get("id", "")
    if not result.endswith("_dagger") or "key" not in recipe:
        continue
    # the blade is the B (metal) or H (stone etc.) ingredient
    blade = recipe["key"].get("B") or recipe["key"].get("H")
    recipe["pattern"] = ["B", "H"]
    recipe["key"] = {"B": blade, "H": "got:hilt"}
    path.write_text(json.dumps(recipe, indent=2) + "\n", encoding="utf-8", newline="\n")
    print(result, "=", blade, "+ got:hilt")
"""

# ==================== add_jei ====================
ADD_JEI = r"""
import json
from pathlib import Path

J = Path("src/main/java/net/got")
LANG = Path("src/main/resources/assets/got/lang/en_us.json")
if not J.is_dir():
    raise SystemExit("Run this from the project root (the folder with build.gradle).")

def patch(rel, old, new):
    path = J / rel
    text = path.read_text(encoding="utf-8").replace("\r\n", "\n")
    if new in text:
        return None
    if old not in text:
        raise SystemExit(f"Could not find this in {path}, nothing changed:\n{old}")
    return path, text.replace(old, new, 1)

changes = [
    # oven recipes were never sent to the client, so JEI could not see them
    patch("event/BenchRecipeSync.java", "ModRecipeTypes.FLETCHER_BENCH.get());",
          "ModRecipeTypes.FLETCHER_BENCH.get(),\n                ModRecipeTypes.OVEN.get());"),
    patch("recipe/OvenRecipe.java", "    public float getExperience()",
          "    public ShapedRecipePattern getPattern() { return pattern; }\n\n    public float getExperience()"),
]
for change in filter(None, changes):
    change[0].write_text(change[1], encoding="utf-8", newline="\n")

(J / "client/GotSyncedRecipes.java").write_text('''package net.got.client;

import net.got.GotMod;
import net.minecraft.world.item.crafting.RecipeMap;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RecipesReceivedEvent;

/** Keeps the synced recipes for JEI. Runs before JEI's own listener (which is LOWEST). */
@EventBusSubscriber(modid = GotMod.MODID, value = Dist.CLIENT)
public final class GotSyncedRecipes {

    private static RecipeMap recipes = RecipeMap.EMPTY;

    private GotSyncedRecipes() {}

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onRecipesReceived(RecipesReceivedEvent event) {
        recipes = event.getRecipeMap();
    }

    public static RecipeMap get() {
        return recipes;
    }
}
''', encoding="utf-8")

(J / "compat/jei/GotJeiPlugin.java").write_text('''package net.got.compat.jei;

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
''', encoding="utf-8")

lang = json.loads(LANG.read_text(encoding="utf-8"))
lang.update({
    "jei.got.smithing_anvil": "Smithing Anvil (hot metal)",
    "jei.got.carpentry_bench": "Carpentry Bench",
    "jei.got.smithing_bench": "Smithing Bench",
    "jei.got.bowyer_bench": "Bowyer's Bench",
    "jei.got.fletcher_bench": "Fletching Table",
    "jei.got.alloy": "Forge Alloying",
    "jei.got.oven": "Oven",
})
LANG.write_text(json.dumps(lang, indent=2, ensure_ascii=False) + "\n", encoding="utf-8")
"""

for step in ("fix_shafts", "add_carpenter", "fix_daggers", "add_jei"):
    print("\n==", step)
    exec(compile(globals()[step.upper()], step, "exec"), {})
print("\nAll done.")
