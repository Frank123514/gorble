package net.got.event.entity.npc.data;

import net.got.brigandine.BrigandineSlotData;
import net.got.cloak.CloakSlotData;
import net.got.coif.CoifSlotData;
import net.got.gambeson.GambesonSlotData;
import net.got.hauberk.HauberkSlotData;
import net.got.init.ModItems;
import net.got.plate.PlatePiece;
import net.got.plate.PlateSlotData;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;

/**
 * What an NPC wears for its rank (and region). Weapons are handled by the entity itself.
 * Leather boots are NOT handled here: every NPC gets them in SmallfolkEntity#equipForRank (Hornfoots excepted).
 *
 * <ul>
 *   <li>Peasant: nothing, except a {@link #CIVILIAN_PADDED_COIF} chance of a padded coif.</li>
 *   <li>Every fighter (levy and up): a kite shield in the off hand; heavy cavalry a round shield.</li>
 *   <li>Levy (every region): gambeson + padded coif.</li>
 *   <li>Man-at-arms and skilled, NORTH ONLY for now: gambeson, hauberk, boiled leather jerkin, wool breeches,
 *       leather boots, and a head variation (bascinet / mail coif + bascinet / mail coif alone).
 *       North heavy cavalry also gets spaulders, vambraces and a gorget on top of that.</li>
 *   <li>Man-at-arms and skilled in any other region: placeholder (gambeson only) until that region's
 *       loadout is written.</li>
 *   <li>Free Folk fighters (every clan; villagers get nothing): NO gambeson and no body armour at all, their fur and hides are in the skin.
 *       Some wear the fur cloak (cloak slot). On top of that, only the odd conical cap / skull cap / half helm,
 *       or the odd pair of spaulders; both together is rare.</li>
 * </ul>
 */
public final class NpcLoadout {

    public static final String NORTH = "north";

    /** Chance that a civilian (non-freefolk) wears a padded coif. */
    private static final float CIVILIAN_PADDED_COIF = 0.40F;

    // ---- Free Folk gear odds (one roll per NPC; each slice is exclusive, the rest wear nothing) ----
    private static final float FREEFOLK_HELM_ONLY      = 0.17F;   // cap / skull cap / half helm
    private static final float FREEFOLK_SPAULDERS_ONLY = 0.12F;   // spaulders
    private static final float FREEFOLK_BOTH           = 0.03F;   // rare: helmet AND spaulders
    /** Chance a freefolk wears the fur cloak. Rolled separately from the helmet / spaulders; 1.0 = every one of them. */
    private static final float FREEFOLK_FUR_CLOAK      = 0.35F;

    /** Every freefolk clan: the generic freefolk region plus all subculture region ids. */
    private static boolean isFreefolk(String region) {
        return net.got.event.entity.npc.smallfolk.FreefolkSubculture.isFreefolkRegion(region);
    }

    public static void apply(LivingEntity e, NpcRank rank, String region, RandomSource rand) {
        applyBody(e, rank, region, rand);
        // Shields: every fighter carries a kite shield, heavy cavalry a round one. Civilians carry none.
        if (rank.tier != NpcRank.Tier.CIVILIAN) {
            e.setItemSlot(EquipmentSlot.OFFHAND, new ItemStack(
                    rank == NpcRank.HEAVY_CAVALRY ? ModItems.ROUND_SHIELD.get() : ModItems.KITE_SHIELD.get()));
        }
    }

    private static void applyBody(LivingEntity e, NpcRank rank, String region, RandomSource rand) {
        if (isFreefolk(region)) {          // before the tier switch so they never get the gambeson placeholder
            if (rank.tier != NpcRank.Tier.CIVILIAN) freefolk(e, rand);   // villagers wear no gear
            return;
        }
        switch (rank.tier) {
            case CIVILIAN -> {
                // some smallfolk wear a padded coif
                if (rand.nextFloat() < CIVILIAN_PADDED_COIF) {
                    e.setItemSlot(EquipmentSlot.HEAD, new ItemStack(ModItems.PADDED_COIF.get()));
                }
            }
            case LEVY -> {
                gambeson(e);
                e.setItemSlot(EquipmentSlot.HEAD, new ItemStack(ModItems.PADDED_COIF.get()));
            }
            case MAN_AT_ARMS, SKILLED -> {
                if (NORTH.equals(region)) {
                    northFighter(e, rank, rand);
                } else {
                    gambeson(e);   // TODO: write this region's man-at-arms / skilled loadout
                }
            }
        }
    }

    private static void northFighter(LivingEntity e, NpcRank rank, RandomSource rand) {
        gambeson(e);
        HauberkSlotData.set(e, new ItemStack(ModItems.IRON_HAUBERK.get()));
        BrigandineSlotData.set(e, new ItemStack(ModItems.BOILED_LEATHER_JERKIN.get()));   // jerkin lives in the outer-layer slot
        e.setItemSlot(EquipmentSlot.LEGS, new ItemStack(ModItems.WOOL_BREECHES.get()));

        // Head variation: bascinet alone, mail coif under a bascinet, or just a mail coif.
        float r = rand.nextFloat();
        if (r < 0.40F) {
            e.setItemSlot(EquipmentSlot.HEAD, new ItemStack(ModItems.IRON_BASCINET.get()));
        } else if (r < 0.75F) {
            CoifSlotData.set(e, new ItemStack(ModItems.IRON_MAIL_COIF.get()));
            e.setItemSlot(EquipmentSlot.HEAD, new ItemStack(ModItems.IRON_BASCINET.get()));
        } else {
            CoifSlotData.set(e, new ItemStack(ModItems.IRON_MAIL_COIF.get()));
        }

        if (rank == NpcRank.HEAVY_CAVALRY) {
            PlateSlotData.set(e, PlatePiece.SPAULDERS, new ItemStack(ModItems.IRON_SPAULDERS.get()));
            PlateSlotData.set(e, PlatePiece.VAMBRACES, new ItemStack(ModItems.IRON_VAMBRACES.get()));
            PlateSlotData.set(e, PlatePiece.GORGET,    new ItemStack(ModItems.IRON_GORGET.get()));
        }
    }

    /** No gambeson, no body armour. Sometimes the fur cloak, and occasionally a light helmet and/or spaulders, both together only rarely. */
    private static void freefolk(LivingEntity e, RandomSource rand) {
        if (rand.nextFloat() < FREEFOLK_FUR_CLOAK) {
            CloakSlotData.set(e, new ItemStack(ModItems.FUR_CLOAK.get()));
        }
        float r = rand.nextFloat();
        boolean helm      = r < FREEFOLK_HELM_ONLY
                         || (r >= FREEFOLK_HELM_ONLY + FREEFOLK_SPAULDERS_ONLY
                             && r < FREEFOLK_HELM_ONLY + FREEFOLK_SPAULDERS_ONLY + FREEFOLK_BOTH);
        boolean spaulders = (r >= FREEFOLK_HELM_ONLY && r < FREEFOLK_HELM_ONLY + FREEFOLK_SPAULDERS_ONLY + FREEFOLK_BOTH);

        if (helm) {
            float h = rand.nextFloat();
            var item = h < 0.40F ? ModItems.IRON_CONICAL_CAP.get()
                     : h < 0.75F ? ModItems.IRON_SKULL_CAP.get()
                     :             ModItems.IRON_HALFHELM.get();
            e.setItemSlot(EquipmentSlot.HEAD, new ItemStack(item));
        }
        if (spaulders) {
            PlateSlotData.set(e, PlatePiece.SPAULDERS, new ItemStack(ModItems.IRON_SPAULDERS.get()));
        }
    }

    private static void gambeson(LivingEntity e) {
        GambesonSlotData.set(e, new ItemStack(ModItems.GAMBESON.get()));
    }

    private NpcLoadout() {}
}
