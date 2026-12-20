package net.got.item;

import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;

/**
 * Helpers for valuing, deducting, crediting, and formatting GoT coins across all denominations.
 */
public final class CoinWallet {

    private static final Coin[] DESCENDING = {
            Coin.DRAGON, Coin.MOON, Coin.STAG, Coin.STAR,
            Coin.GROAT, Coin.HALFGROAT, Coin.PENNY, Coin.HALFPENNY
    };

    private static final Coin[] ASCENDING = {
            Coin.HALFPENNY, Coin.PENNY, Coin.HALFGROAT, Coin.GROAT,
            Coin.STAR, Coin.STAG, Coin.MOON, Coin.DRAGON
    };

    private CoinWallet() {}

    /**
     * Deducts {@code halfpennies} from the player's total coin wealth,
     * consuming smaller denominations first and returning exact change in canonical coins.
     */
    public static boolean spend(Player player, long halfpennies) {
        if (halfpennies <= 0) return true;
        Inventory inv = player.getInventory();
        if (Coin.totalWealth(inv) < halfpennies) {
            return false;
        }

        long collected = 0;
        for (Coin coin : ASCENDING) {
            if (collected >= halfpennies) break;
            int available = coin.countIn(inv);
            if (available <= 0) continue;

            long needed = halfpennies - collected;
            int maxNeeded = (int) Math.min(available, (needed + coin.value - 1) / coin.value);
            if (maxNeeded > 0 && coin.removeFrom(inv, maxNeeded)) {
                collected += (long) maxNeeded * coin.value;
            }
        }

        if (collected < halfpennies) {
            // Rollback safeguard (unreachable when totalWealth >= halfpennies)
            credit(player, collected);
            return false;
        }

        long change = collected - halfpennies;
        if (change > 0) {
            credit(player, change);
        }
        inv.setChanged();
        player.inventoryMenu.broadcastChanges();
        return true;
    }

    /**
     * Credits {@code halfpennies} to the player using largest-possible canonical coin denominations.
     */
    public static void credit(Player player, long halfpennies) {
        if (halfpennies <= 0) return;
        long rem = halfpennies;
        Inventory inv = player.getInventory();
        for (Coin coin : DESCENDING) {
            if (rem < coin.value) continue;
            long count = rem / coin.value;
            rem %= coin.value;
            while (count > 0) {
                int stackCount = (int) Math.min(64L, count);
                giveOrDrop(player, coin.stack(stackCount));
                count -= stackCount;
            }
        }
        inv.setChanged();
        player.inventoryMenu.broadcastChanges();
    }

    public static void giveOrDrop(Player player, ItemStack stack) {
        if (stack.isEmpty()) return;
        Inventory inv = player.getInventory();
        if (!inv.add(stack) || !stack.isEmpty()) {
            player.drop(stack, false);
        }
    }

    public static int countItem(Inventory inv, Item item) {
        int total = 0;
        for (int i = 0; i < inv.getContainerSize(); i++) {
            ItemStack s = inv.getItem(i);
            if (s.is(item)) {
                total += s.getCount();
            }
        }
        return total;
    }

    public static boolean removeItem(Inventory inv, Item item, int amount) {
        if (amount <= 0) return true;
        if (countItem(inv, item) < amount) return false;
        int remaining = amount;
        for (int i = 0; i < inv.getContainerSize() && remaining > 0; i++) {
            ItemStack s = inv.getItem(i);
            if (s.is(item)) {
                int take = Math.min(remaining, s.getCount());
                s.shrink(take);
                remaining -= take;
            }
        }
        inv.setChanged();
        return true;
    }

    public static String formatAmount(long halfpennies) {
        long abs = Math.abs(halfpennies);
        if (abs == 0) return "0 Halfpennies";

        List<String> parts = new ArrayList<>();
        long rem = abs;
        for (Coin coin : DESCENDING) {
            if (rem < coin.value) continue;
            long cnt = rem / coin.value;
            rem %= coin.value;
            parts.add(cnt + " " + coinLabel(coin, cnt));
            if (parts.size() >= 3) break;
        }
        return String.join(", ", parts);
    }

    public static String formatCompact(long halfpennies) {
        long abs = Math.abs(halfpennies);
        if (abs == 0) return "0 HP";

        List<String> parts = new ArrayList<>();
        long rem = abs;
        for (Coin coin : DESCENDING) {
            if (rem < coin.value) continue;
            long cnt = rem / coin.value;
            rem %= coin.value;
            parts.add(cnt + " " + shortLabel(coin, cnt));
            if (parts.size() >= 2) break;
        }
        return String.join(" ", parts);
    }

    private static String coinLabel(Coin coin, long count) {
        return switch (coin) {
            case DRAGON -> count == 1 ? "Dragon" : "Dragons";
            case MOON -> count == 1 ? "Moon" : "Moons";
            case STAG -> count == 1 ? "Stag" : "Stags";
            case STAR -> count == 1 ? "Star" : "Stars";
            case GROAT -> count == 1 ? "Groat" : "Groats";
            case HALFGROAT -> count == 1 ? "Halfgroat" : "Halfgroats";
            case PENNY -> count == 1 ? "Penny" : "Pennies";
            case HALFPENNY -> count == 1 ? "Halfpenny" : "Halfpennies";
        };
    }

    private static String shortLabel(Coin coin, long count) {
        return switch (coin) {
            case DRAGON -> "Dr";
            case MOON -> "Mn";
            case STAG -> count == 1 ? "Stag" : "Stags";
            case STAR -> count == 1 ? "Star" : "Stars";
            case GROAT -> count == 1 ? "Groat" : "Groats";
            case HALFGROAT -> "HG";
            case PENNY -> count == 1 ? "Penny" : "Pence";
            case HALFPENNY -> "HP";
        };
    }
}
