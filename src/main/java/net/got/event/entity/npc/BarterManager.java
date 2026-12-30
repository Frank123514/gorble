package net.got.event.entity.npc;

import net.got.event.entity.npc.data.NpcOccupation;
import net.got.event.entity.npc.data.NpcPersonality;
import net.got.event.entity.npc.data.NpcTrades;
import net.got.event.entity.npc.smallfolk.SmallfolkEntity;
import net.got.item.Coin;
import net.got.item.CoinWallet;
import net.got.network.BarterResponsePayload;
import net.got.network.TradeResultPayload;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Server-authoritative trade basket executor and Kingdom Come: Deliverance-style bartering engine.
 */
public final class BarterManager {

    private static final Map<UUID, Session> SESSIONS = new ConcurrentHashMap<>();

    private BarterManager() {}

    public static void clearSession(UUID playerId) {
        SESSIONS.remove(playerId);
    }

    public static void handleDirectTrade(
            ServerPlayer player, SmallfolkEntity npc, int[] buyCounts, int[] sellCounts) {
        BasketTotals totals = computeTotals(npc.getOccupation(), buyCounts, sellCounts);
        if (totals == null) {
            PacketDistributor.sendToPlayer(player, new TradeResultPayload(
                    npc.getId(), false, "Pick at least one item to buy or sell."));
            return;
        }

        boolean playerPays = totals.netCost >= 0;
        long absNet = Math.abs(totals.netCost);
        String error = executeBasket(player, npc, totals, buyCounts, sellCounts, absNet, playerPays);
        if (error != null) {
            PacketDistributor.sendToPlayer(player, new TradeResultPayload(npc.getId(), false, error));
            return;
        }

        npc.extendTalkTimer(1200);
        String msg = NpcDialogue.randomTradeComplete(npc.getRandom());
        PacketDistributor.sendToPlayer(player, new TradeResultPayload(npc.getId(), true, msg));
    }

    public static void startBarter(
            ServerPlayer player, SmallfolkEntity npc, int[] buyCounts, int[] sellCounts) {
        String npcName = displayNpcName(npc);
        if (npc.isBarterOnCooldown()) {
            PacketDistributor.sendToPlayer(player, new BarterResponsePayload(
                    npc.getId(),
                    BarterResponsePayload.STATUS_COOLDOWN,
                    true,
                    npcName,
                    "I still haven't cooled down from your last insult. Come back shortly.",
                    0L, 0L, 0L, 0L, 0, npc.getRemainingBarterCooldownSeconds()));
            return;
        }

        BasketTotals totals = computeTotals(npc.getOccupation(), buyCounts, sellCounts);
        if (totals == null || totals.netCost == 0L) {
            PacketDistributor.sendToPlayer(player, new BarterResponsePayload(
                    npc.getId(),
                    BarterResponsePayload.STATUS_COOLDOWN,
                    true,
                    npcName,
                    "There's no coin left between us to haggle over.",
                    0L, 0L, 0L, 0L, 100, 0));
            return;
        }

        // Verify player actually holds every item they put into Sell
        String sellCheck = verifySellItems(player.getInventory(), totals.sellOffers, sellCounts);
        if (sellCheck != null) {
            PacketDistributor.sendToPlayer(player, new BarterResponsePayload(
                    npc.getId(),
                    BarterResponsePayload.STATUS_COOLDOWN,
                    true,
                    npcName,
                    sellCheck,
                    0L, 0L, 0L, 0L, 100, 0));
            return;
        }

        boolean playerPays = totals.netCost > 0;
        long baseAmount = Math.abs(totals.netCost);
        PersonalityProfile profile = profileFor(npc.getPersonality(), npc.getRandom());

        long minOffer;
        long maxOffer;
        long reservation;
        if (playerPays) {
            minOffer = Math.max(1L, Math.round(baseAmount * 0.62));
            maxOffer = baseAmount + Math.max(1L, Math.round(baseAmount * 0.12));
            reservation = Math.max(1L, Math.round(baseAmount * profile.buyReservationFactor));
        } else {
            minOffer = Math.max(1L, baseAmount - Math.max(1L, Math.round(baseAmount * 0.12)));
            maxOffer = Math.max(baseAmount + 1L, Math.round(baseAmount * 1.38));
            reservation = Math.max(baseAmount, Math.round(baseAmount * profile.sellReservationFactor));
        }

        Session session = new Session(
                npc.getId(),
                npc.getOccupation(),
                buyCounts.clone(),
                sellCounts.clone(),
                playerPays,
                baseAmount,
                baseAmount,
                minOffer,
                maxOffer,
                reservation,
                profile.initialPatience,
                profile.strictness);
        SESSIONS.put(player.getUUID(), session);
        npc.extendTalkTimer(1200);

        PacketDistributor.sendToPlayer(player, new BarterResponsePayload(
                npc.getId(),
                BarterResponsePayload.STATUS_OPEN,
                session.playerPays,
                npcName,
                NpcDialogue.randomBarterStart(npc.getRandom()),
                session.baseAmount,
                session.merchantDemand,
                session.minOffer,
                session.maxOffer,
                session.patience,
                0));
    }

    public static void handleOffer(ServerPlayer player, SmallfolkEntity npc, long offeredAmount) {
        String npcName = displayNpcName(npc);
        Session session = SESSIONS.get(player.getUUID());
        if (session == null || session.entityId != npc.getId()) {
            PacketDistributor.sendToPlayer(player, new BarterResponsePayload(
                    npc.getId(),
                    BarterResponsePayload.STATUS_COOLDOWN,
                    true,
                    npcName,
                    "Our bargain has already closed.",
                    0L, 0L, 0L, 0L, 0, 0));
            return;
        }

        npc.extendTalkTimer(1200);
        long offer = Mth.clamp(offeredAmount, session.minOffer, session.maxOffer);
        RandomSource rand = npc.getRandom();

        // When buying (playerPays), favorable to merchant means offer >= threshold.
        // When selling (!playerPays), favorable to merchant means offer <= threshold.
        boolean meetsDemand = session.playerPays
                ? offer >= session.merchantDemand
                : offer <= session.merchantDemand;

        boolean withinReservation = session.playerPays
                ? offer >= session.reservationPrice
                : offer <= session.reservationPrice;

        // Close gap within <= 2% also succeeds if within reservation or within 1 halfpenny of demand
        boolean tinyGap = Math.abs(offer - session.merchantDemand) <= 1L && session.patience >= 35;

        if (meetsDemand || withinReservation || tinyGap) {
            BasketTotals totals = computeTotals(session.occupation, session.buyCounts, session.sellCounts);
            if (totals == null) {
                SESSIONS.remove(player.getUUID());
                return;
            }
            String err = executeBasket(
                    player, npc, totals, session.buyCounts, session.sellCounts, offer, session.playerPays);
            if (err != null) {
                PacketDistributor.sendToPlayer(player, new BarterResponsePayload(
                        npc.getId(),
                        BarterResponsePayload.STATUS_COUNTER,
                        session.playerPays,
                        npcName,
                        err,
                        session.baseAmount,
                        session.merchantDemand,
                        session.minOffer,
                        session.maxOffer,
                        session.patience,
                        0));
                return;
            }

            SESSIONS.remove(player.getUUID());
            PacketDistributor.sendToPlayer(player, new BarterResponsePayload(
                    npc.getId(),
                    BarterResponsePayload.STATUS_ACCEPTED,
                    session.playerPays,
                    npcName,
                    NpcDialogue.randomBarterAccepted(rand),
                    session.baseAmount,
                    offer,
                    session.minOffer,
                    session.maxOffer,
                    session.patience,
                    0));
            return;
        }

        // Player offer was greedier than merchant's reservation price -> compute patience loss
        double greedGap = session.playerPays
                ? (double) (session.reservationPrice - offer) / Math.max(1.0, session.baseAmount)
                : (double) (offer - session.reservationPrice) / Math.max(1.0, session.baseAmount);

        int loss = (int) Math.round((14.0 + greedGap * 115.0) * session.strictness) + rand.nextInt(5);
        loss = Mth.clamp(loss, 12, 55);
        session.patience = Math.max(0, session.patience - loss);

        if (session.patience <= 0) {
            SESSIONS.remove(player.getUUID());
            npc.triggerBarterCooldown(1200);
            PacketDistributor.sendToPlayer(player, new BarterResponsePayload(
                    npc.getId(),
                    BarterResponsePayload.STATUS_FAILED,
                    session.playerPays,
                    npcName,
                    NpcDialogue.randomBarterFailed(rand),
                    session.baseAmount,
                    session.merchantDemand,
                    session.minOffer,
                    session.maxOffer,
                    0,
                    60));
            return;
        }

        // Step merchant's counter-offer closer to reservation price
        long nextDemand;
        if (session.playerPays) {
            long target = Math.max(session.reservationPrice, (offer + session.merchantDemand) / 2L);
            nextDemand = Math.min(session.merchantDemand, Math.max(session.reservationPrice, target));
            if (nextDemand == session.merchantDemand && session.merchantDemand > session.reservationPrice) {
                nextDemand--;
            }
        } else {
            long target = Math.min(session.reservationPrice, (offer + session.merchantDemand) / 2L);
            nextDemand = Math.max(session.merchantDemand, Math.min(session.reservationPrice, target));
            if (nextDemand == session.merchantDemand && session.merchantDemand < session.reservationPrice) {
                nextDemand++;
            }
        }
        session.merchantDemand = nextDemand;

        boolean stern = session.patience <= 45 || greedGap >= 0.15;
        String line = NpcDialogue.formatCounterOffer(stern, CoinWallet.formatAmount(nextDemand), rand);

        PacketDistributor.sendToPlayer(player, new BarterResponsePayload(
                npc.getId(),
                BarterResponsePayload.STATUS_COUNTER,
                session.playerPays,
                npcName,
                line,
                session.baseAmount,
                session.merchantDemand,
                session.minOffer,
                session.maxOffer,
                session.patience,
                0));
    }

    private static String executeBasket(
            ServerPlayer player, SmallfolkEntity npc, BasketTotals totals,
            int[] buyCounts, int[] sellCounts, long absCoins, boolean playerPays) {
        Inventory inv = player.getInventory();

        String sellErr = verifySellItems(inv, totals.sellOffers, sellCounts);
        if (sellErr != null) {
            return sellErr;
        }

        if (playerPays && absCoins > 0 && Coin.totalWealth(inv) < absCoins) {
            return "You lack the " + CoinWallet.formatAmount(absCoins) + " needed for this deal.";
        }

        // Remove sold items first
        for (int i = 0; i < totals.sellOffers.size() && i < sellCounts.length; i++) {
            int qty = sellCounts[i];
            if (qty <= 0) continue;
            NpcTrades.SellOffer offer = totals.sellOffers.get(i);
            CoinWallet.removeItem(inv, offer.costItem(), offer.costCount() * qty);
        }

        // Settle net coin balance
        if (absCoins > 0) {
            if (playerPays) {
                if (!CoinWallet.spend(player, absCoins)) {
                    return "Unable to count your coins properly.";
                }
            } else {
                CoinWallet.credit(player, absCoins);
            }
        }

        // Deliver bought items
        for (int i = 0; i < totals.buyOffers.size() && i < buyCounts.length; i++) {
            int qty = buyCounts[i];
            if (qty <= 0) continue;
            NpcTrades.BuyOffer offer = totals.buyOffers.get(i);
            int totalItems = offer.payCount() * qty;
            while (totalItems > 0) {
                int stackSize = Math.min(offer.payItem().getDefaultMaxStackSize(), totalItems);
                CoinWallet.giveOrDrop(player, new ItemStack(offer.payItem(), stackSize));
                totalItems -= stackSize;
            }
        }

        inv.setChanged();
        player.inventoryMenu.broadcastChanges();
        npc.level().broadcastEntityEvent(npc, (byte) 14);
        return null;
    }

    private static String verifySellItems(
            Inventory inv, List<NpcTrades.SellOffer> sellOffers, int[] sellCounts) {
        for (int i = 0; i < sellOffers.size() && i < sellCounts.length; i++) {
            int qty = sellCounts[i];
            if (qty <= 0) continue;
            NpcTrades.SellOffer offer = sellOffers.get(i);
            int need = offer.costCount() * qty;
            if (CoinWallet.countItem(inv, offer.costItem()) < need) {
                return "You do not have enough " + offer.costStack().getHoverName().getString() + " to sell.";
            }
        }
        return null;
    }

    private static BasketTotals computeTotals(NpcOccupation occ, int[] buyCounts, int[] sellCounts) {
        if (!occ.canTrade()) return null;
        List<NpcTrades.BuyOffer> buys = NpcTrades.getBuyOffers(occ);
        List<NpcTrades.SellOffer> sells = NpcTrades.getSellOffers(occ);

        long buyTotal = 0L;
        long sellTotal = 0L;
        boolean any = false;

        for (int i = 0; i < buys.size() && i < buyCounts.length; i++) {
            int c = Math.max(0, Math.min(99, buyCounts[i]));
            buyCounts[i] = c;
            if (c > 0) {
                any = true;
                buyTotal += buys.get(i).halfpennyValue() * c;
            }
        }
        for (int i = 0; i < sells.size() && i < sellCounts.length; i++) {
            int c = Math.max(0, Math.min(99, sellCounts[i]));
            sellCounts[i] = c;
            if (c > 0) {
                any = true;
                sellTotal += sells.get(i).halfpennyValue() * c;
            }
        }
        if (!any) return null;
        return new BasketTotals(buys, sells, buyTotal - sellTotal);
    }

    private static String displayNpcName(SmallfolkEntity npc) {
        return npc.getNpcName().isEmpty()
                ? npc.getType().getDescription().getString()
                : npc.getTitledName();
    }

    private static PersonalityProfile profileFor(NpcPersonality p, RandomSource rand) {
        return switch (p) {
            case FRIENDLY -> new PersonalityProfile(
                    0.74 + rand.nextDouble() * 0.06,
                    1.20 + rand.nextDouble() * 0.06,
                    100, 0.85);
            case PIOUS, BRAVE -> new PersonalityProfile(
                    0.79 + rand.nextDouble() * 0.06,
                    1.15 + rand.nextDouble() * 0.06,
                    100, 1.0);
            case CAUTIOUS -> new PersonalityProfile(
                    0.83 + rand.nextDouble() * 0.06,
                    1.11 + rand.nextDouble() * 0.05,
                    90, 1.15);
            case GRUFF, SUSPICIOUS -> new PersonalityProfile(
                    0.86 + rand.nextDouble() * 0.06,
                    1.08 + rand.nextDouble() * 0.05,
                    85, 1.25);
        };
    }

    private record BasketTotals(
            List<NpcTrades.BuyOffer> buyOffers,
            List<NpcTrades.SellOffer> sellOffers,
            long netCost) {}

    private record PersonalityProfile(
            double buyReservationFactor,
            double sellReservationFactor,
            int initialPatience,
            double strictness) {}

    private static final class Session {
        final int entityId;
        final NpcOccupation occupation;
        final int[] buyCounts;
        final int[] sellCounts;
        final boolean playerPays;
        final long baseAmount;
        long merchantDemand;
        final long minOffer;
        final long maxOffer;
        final long reservationPrice;
        int patience;
        final double strictness;

        Session(int entityId, NpcOccupation occupation, int[] buyCounts, int[] sellCounts,
                boolean playerPays, long baseAmount, long merchantDemand,
                long minOffer, long maxOffer, long reservationPrice,
                int patience, double strictness) {
            this.entityId = entityId;
            this.occupation = occupation;
            this.buyCounts = buyCounts;
            this.sellCounts = sellCounts;
            this.playerPays = playerPays;
            this.baseAmount = baseAmount;
            this.merchantDemand = merchantDemand;
            this.minOffer = minOffer;
            this.maxOffer = maxOffer;
            this.reservationPrice = reservationPrice;
            this.patience = patience;
            this.strictness = strictness;
        }
    }
}
