package net.got.event.entity.npc.data;

import net.got.item.Coin;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.Collections;
import java.util.List;

public final class NpcTrades {

    private NpcTrades() {}

    public static List<BuyOffer> getBuyOffers(NpcOccupation occ) {
        if (!occ.canTrade()) return Collections.emptyList();
        return switch (occ) {
            case SMITH   -> SMITH_BUY;
            case MASTER_ARMORER -> java.util.stream.Stream.concat(SMITH_BUY.stream(), ARMORER_BUY.stream()).toList();
            case BOWYER  -> BOWYER_BUY;
            case CARPENTER -> CARPENTER_BUY;
            case FLETCHER -> FLETCHER_BUY;
            case FARMER  -> FARMER_BUY;
            case BARKEEP -> BARKEEP_BUY;
            case BAKER   -> BAKER_BUY;
            default      -> Collections.emptyList();
        };
    }

    public static List<SellOffer> getSellOffers(NpcOccupation occ) {
        if (!occ.canTrade()) return Collections.emptyList();
        return switch (occ) {
            case SMITH   -> SMITH_SELL;
            case MASTER_ARMORER -> java.util.stream.Stream.concat(SMITH_SELL.stream(), ARMORER_SELL.stream()).toList();
            case BOWYER  -> BOWYER_SELL;
            case CARPENTER -> CARPENTER_SELL;
            case FLETCHER -> FLETCHER_SELL;
            case FARMER  -> FARMER_SELL;
            case BARKEEP -> BARKEEP_SELL;
            case BAKER   -> BAKER_SELL;
            default      -> Collections.emptyList();
        };
    }

    private static final List<BuyOffer> SMITH_BUY = List.of(
        new BuyOffer(Coin.GROAT,  4, Items.IRON_INGOT,      2),
        new BuyOffer(Coin.STAR,   3, Items.IRON_PICKAXE,    1),
        new BuyOffer(Coin.STAR,   2, Items.IRON_SHOVEL,     1),
        new BuyOffer(Coin.GROAT,  3, Items.SHEARS,          1)
    );
    private static final List<SellOffer> SMITH_SELL = List.of(
        new SellOffer(Items.IRON_INGOT,  3, Coin.GROAT,  2),
        new SellOffer(Items.GOLD_INGOT,  2, Coin.STAR,   3),
        new SellOffer(Items.COAL,       16, Coin.GROAT,  1)
    );

    private static final List<BuyOffer> ARMORER_BUY = List.of(
        new BuyOffer(Coin.STAG,   1, Items.IRON_SWORD,      1),
        new BuyOffer(Coin.STAG,   2, Items.IRON_CHESTPLATE, 1),
        new BuyOffer(Coin.STAG,   1, net.got.init.ModItems.STEEL_ARMOR_PLATE.get(), 1),
        new BuyOffer(Coin.MOON,   1, Items.DIAMOND_SWORD,   1)
    );
    private static final List<SellOffer> ARMORER_SELL = List.of(
        new SellOffer(Items.IRON_INGOT,  3, Coin.GROAT,  2),
        new SellOffer(Items.COAL,       16, Coin.GROAT,  1)
    );

    private static final List<BuyOffer> CARPENTER_BUY = List.of(
        new BuyOffer(Coin.PENNY, 3, net.got.init.ModItems.SHAFT.get(),       4),
        new BuyOffer(Coin.GROAT, 1, net.got.init.ModItems.HILT.get(),        1),
        new BuyOffer(Coin.GROAT, 2, net.got.init.ModItems.LONG_HILT.get(),   1),
        new BuyOffer(Coin.STAG,  1, net.got.init.ModItems.ROUND_BOARD.get(), 1)
    );
    private static final List<SellOffer> CARPENTER_SELL = List.of(
        new SellOffer(Items.OAK_LOG,    16, Coin.GROAT, 1),
        new SellOffer(Items.SPRUCE_LOG, 16, Coin.GROAT, 1)
    );

    private static final List<BuyOffer> BOWYER_BUY = List.of(
        new BuyOffer(Coin.STAG,  1, Items.BOW,    1),
        new BuyOffer(Coin.GROAT, 1, Items.STRING, 4)
    );
    private static final List<SellOffer> BOWYER_SELL = List.of(
        new SellOffer(Items.STRING, 12, Coin.GROAT, 1),
        new SellOffer(Items.STICK,  32, Coin.PENNY, 3)
    );

    private static final List<BuyOffer> FLETCHER_BUY = List.of(
        new BuyOffer(Coin.GROAT, 1, Items.ARROW,   16),
        new BuyOffer(Coin.PENNY, 3, Items.FEATHER,  8)
    );
    private static final List<SellOffer> FLETCHER_SELL = List.of(
        new SellOffer(Items.FEATHER, 16, Coin.PENNY, 3),
        new SellOffer(Items.FLINT,   16, Coin.PENNY, 3)
    );

    private static final List<BuyOffer> FARMER_BUY = List.of(
        new BuyOffer(Coin.PENNY,  3, Items.WHEAT,  8),
        new BuyOffer(Coin.PENNY,  2, Items.CARROT, 6),
        new BuyOffer(Coin.PENNY,  2, Items.POTATO, 6),
        new BuyOffer(Coin.GROAT,  1, Items.BREAD,  4)
    );
    private static final List<SellOffer> FARMER_SELL = List.of(
        new SellOffer(Items.WHEAT,  20, Coin.PENNY, 3),
        new SellOffer(Items.CARROT, 12, Coin.PENNY, 2),
        new SellOffer(Items.POTATO, 12, Coin.PENNY, 2)
    );

    private static final List<BuyOffer> BARKEEP_BUY = List.of(
        new BuyOffer(Coin.GROAT, 1, Items.COOKED_BEEF,   2),
        new BuyOffer(Coin.PENNY, 3, Items.BREAD,          3),
        new BuyOffer(Coin.GROAT, 2, Items.HONEY_BOTTLE,   2),
        new BuyOffer(Coin.GROAT, 1, Items.MUSHROOM_STEW,  1)
    );
    private static final List<SellOffer> BARKEEP_SELL = List.of(
        new SellOffer(Items.WHEAT,      10, Coin.PENNY, 2),
        new SellOffer(Items.SUGAR_CANE,  8, Coin.PENNY, 1)
    );

    private static final List<BuyOffer> BAKER_BUY = List.of(
        new BuyOffer(Coin.PENNY, 2, Items.BREAD,       4),
        new BuyOffer(Coin.GROAT, 1, Items.COOKIE,      8),
        new BuyOffer(Coin.STAG,  1, Items.CAKE,        1),
        new BuyOffer(Coin.GROAT, 1, Items.PUMPKIN_PIE, 2)
    );
    private static final List<SellOffer> BAKER_SELL = List.of(
        new SellOffer(Items.WHEAT, 15, Coin.PENNY, 3),
        new SellOffer(Items.EGG,    8, Coin.PENNY, 1),
        new SellOffer(Items.SUGAR,  8, Coin.PENNY, 1)
    );

    public record BuyOffer(Coin coinType, int coinCost, Item payItem, int payCount) {
        public ItemStack coinStack()   { return coinType.stack(coinCost); }
        public ItemStack payStack()    { return new ItemStack(payItem, payCount); }
        public long halfpennyValue()   { return (long) coinCost * coinType.value; }
    }

    public record SellOffer(Item costItem, int costCount, Coin coinType, int coinPay) {
        public ItemStack costStack()   { return new ItemStack(costItem, costCount); }
        public ItemStack coinStack()   { return coinType.stack(coinPay); }
        public long halfpennyValue()   { return (long) coinPay * coinType.value; }
    }
}
